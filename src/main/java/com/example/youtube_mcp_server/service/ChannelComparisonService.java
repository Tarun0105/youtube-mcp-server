package com.example.youtube_mcp_server.service;

import com.example.youtube_mcp_server.YoutubeProperties;
import io.modelcontextprotocol.spec.McpSchema.GetPromptResult;
import io.modelcontextprotocol.spec.McpSchema.PromptMessage;
import io.modelcontextprotocol.spec.McpSchema.Role;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import org.springaicommunity.mcp.annotation.McpPrompt;
import org.springaicommunity.mcp.annotation.McpTool;
import org.springframework.stereotype.Service;
import org.xml.sax.SAXException;

import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.List;

@Service
public class ChannelComparisonService {
	private final YoutubeProperties properties;
	private final ChannelInfoService channelInfoService;

	public ChannelComparisonService(YoutubeProperties properties, ChannelInfoService channelInfoService) {
		this.properties = properties;
		this.channelInfoService = channelInfoService;
	}

	@McpTool(name = "compare_channels", description = "Compare recent upload activity for configured channels using their public RSS feeds")
	public String compareChannelsTool()
			throws IOException, InterruptedException, ParserConfigurationException, SAXException {
		return compareChannels();
	}

	@McpPrompt(name = "compare_youtube_channels", description = "Instructions for comparing recent upload activity from configured YouTube RSS feeds")
	public GetPromptResult compareChannelsPrompt() {
		String instructions = "Call compare_channels and compare configured channels using only recent RSS entry counts, latest upload titles, and publication dates. "
				+ "Do not infer subscriber counts, views, or audience quality because RSS does not provide those statistics.";
		return new GetPromptResult("Compare recent uploads from configured channels", List.of(
				new PromptMessage(Role.USER, new TextContent(instructions))));
	}

	public String compareChannels()
			throws IOException, InterruptedException, ParserConfigurationException, SAXException {
		if (properties.channels().size() < 2) {
			return "Channel comparison needs at least two configured channels. Currently configured: "
					+ properties.defaultChannel().name() + ".";
		}
		List<ChannelInfoService.ChannelInfo> channels = channelInfoService.getChannelInfoData();
		StringBuilder result = new StringBuilder("Recent upload activity from configured RSS feeds\n");
		for (ChannelInfoService.ChannelInfo channel : channels) {
			result.append("\n").append(channel.configuredName())
					.append(" | recent RSS entries: ").append(channel.recentVideoCount())
					.append(" | latest upload: ").append(channel.latestVideoTitle())
					.append(" | published: ").append(channel.latestPublishedAt());
		}
		channels.stream()
				.filter(channel -> !channel.latestPublishedAt().isBlank())
				.max(Comparator.comparing(channel -> publishedInstant(channel.latestPublishedAt())))
				.ifPresentOrElse(
						channel -> result.append("\nMost recently published RSS entry: ")
								.append(channel.configuredName()).append(" (").append(channel.latestPublishedAt()).append(")"),
						() -> result.append("\nNo publication dates were available in the configured RSS feeds."));
		return result.toString();
	}

	private static Instant publishedInstant(String value) {
		try {
			return OffsetDateTime.parse(value).toInstant();
		}
		catch (DateTimeParseException ignored) {
			return Instant.MIN;
		}
	}
}
