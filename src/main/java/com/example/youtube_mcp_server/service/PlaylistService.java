package com.example.youtube_mcp_server.service;

import com.example.youtube_mcp_server.YoutubeProperties;
import org.springaicommunity.mcp.annotation.McpResource;
import org.springaicommunity.mcp.annotation.McpTool;
import org.springframework.stereotype.Service;
import org.xml.sax.SAXException;

import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Service
public class PlaylistService {
	private final YoutubeProperties properties;
	private final LatestVideosService latestVideos;

	public PlaylistService(YoutubeProperties properties, LatestVideosService latestVideos) {
		this.properties = properties;
		this.latestVideos = latestVideos;
	}

	@McpTool(name = "get_playlists", description = "Show RSS upload feeds for configured channels; YouTube channel RSS does not enumerate playlist collections")
	public String playlistsTool()
			throws IOException, InterruptedException, ParserConfigurationException, SAXException {
		return getPlaylists();
	}

	@McpResource(uri = "youtube://playlists", name = "configured_channel_playlists", description = "RSS upload feeds for configured channels; playlist collections are not present in YouTube channel RSS")
	public String playlistsResource()
			throws IOException, InterruptedException, ParserConfigurationException, SAXException {
		return getPlaylists();
	}

	public String getPlaylists()
			throws IOException, InterruptedException, ParserConfigurationException, SAXException {
		List<String> results = new ArrayList<>();
		for (YoutubeProperties.Channel channel : properties.channels()) {
			LatestVideosService.ChannelFeed feed = latestVideos.getChannelFeed(channel);
			String recentUploads = feed.videos().isEmpty()
					? "No recent uploads were present in the RSS feed."
					: LatestVideosService.formatVideos(feed.videos());
			results.add(channel.name() + ":\n"
					+ "Playlist collections: not exposed by the public channel RSS feed.\n"
					+ "RSS upload feed: " + feed.feedUrl() + "\n"
					+ "Latest RSS uploads (up to " + LatestVideosService.RSS_VIDEO_LIMIT + "):\n"
					+ recentUploads);
		}
		return String.join("\n\n", results);
	}
}
