package com.example.youtube_mcp_server.service;

import com.example.youtube_mcp_server.YoutubeProperties;

import io.modelcontextprotocol.spec.McpSchema.GetPromptResult;
import io.modelcontextprotocol.spec.McpSchema.PromptMessage;
import io.modelcontextprotocol.spec.McpSchema.Role;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import org.springaicommunity.mcp.annotation.McpPrompt;
import org.springaicommunity.mcp.annotation.McpResource;
import org.springaicommunity.mcp.annotation.McpTool;
import org.springaicommunity.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Service;
import org.xml.sax.SAXException;

import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class UnwatchedVideosService {
	private final LatestVideosService latestVideos;
	private final Path historyFile;

	public UnwatchedVideosService(LatestVideosService latestVideos, YoutubeProperties properties) {
		this.latestVideos = latestVideos;
		this.historyFile = properties.watchHistoryFile();
	}

	@McpTool(name = "get_unwatched_videos", description = "List recent RSS videos from the default channel that are not in local watch history")
	public String unwatchedVideosTool() throws IOException, InterruptedException, ParserConfigurationException, SAXException {
		return getUnwatchedVideos();
	}

	@McpTool(name = "mark_video_as_watched", description = "Persist a YouTube video ID in local watch history")
	public synchronized String markVideoAsWatched(
			@McpToolParam(description = "11-character YouTube video ID", required = true) String videoId) throws IOException {
		if (videoId == null || !videoId.matches("[A-Za-z0-9_-]{11}")) {
			throw new IllegalArgumentException("videoId must be an 11-character YouTube video ID");
		}
		Set<String> watched = readHistory();
		if (!watched.add(videoId)) {
			return "Video " + videoId + " is already marked as watched.";
		}
		writeHistory(watched);
		return "Marked video " + videoId + " as watched.";
	}

	@McpResource(uri = "youtube://watch-history", name = "youtube_watch_history", description = "Locally persisted YouTube video IDs marked as watched")
	public synchronized String watchHistoryResource() throws IOException {
		Set<String> watched = readHistory();
		return watched.isEmpty() ? "No videos have been marked as watched."
				: "Watched video IDs (" + watched.size() + "):\n" + String.join("\n", watched);
	}

	@McpPrompt(name = "review_unwatched_videos", description = "Instructions for reviewing recent videos not yet marked as watched")
	public GetPromptResult reviewUnwatchedPrompt() {
		String instructions = "Call get_unwatched_videos to list recent videos not in local watch history. "
				+ "Recommend one based on its title and publication date, then call mark_video_as_watched with its 11-character video ID only after the user confirms they watched it.";
		return new GetPromptResult("Review recent unwatched videos", List.of(
				new PromptMessage(Role.USER, new TextContent(instructions))));
	}

	public synchronized String getUnwatchedVideos() throws IOException, InterruptedException, ParserConfigurationException, SAXException {
		Set<String> watched = readHistory();
		List<LatestVideosService.Video> unwatched = latestVideos.getLatestVideos(15).stream()
				.filter(video -> !watched.contains(video.id()))
				.toList();
		return unwatched.isEmpty() ? "No unwatched videos were found among the latest 15 videos."
				: LatestVideosService.formatVideos(unwatched);
	}

	private Set<String> readHistory() throws IOException {
		if (!Files.exists(historyFile)) {
			return new LinkedHashSet<>();
		}
		return Files.readAllLines(historyFile, StandardCharsets.UTF_8).stream()
				.map(String::trim)
				.filter(id -> id.matches("[A-Za-z0-9_-]{11}"))
				.collect(Collectors.toCollection(LinkedHashSet::new));
	}

	private void writeHistory(Set<String> watched) throws IOException {
		Path parent = historyFile.getParent();
		if (parent != null) {
			Files.createDirectories(parent);
		}
		Files.write(historyFile, watched, StandardCharsets.UTF_8,
				StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
	}
}
