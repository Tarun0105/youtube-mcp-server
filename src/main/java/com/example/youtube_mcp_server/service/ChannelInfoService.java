package com.example.youtube_mcp_server.service;

import com.example.youtube_mcp_server.YoutubeProperties;
import org.springaicommunity.mcp.annotation.McpResource;
import org.springaicommunity.mcp.annotation.McpTool;
import org.springframework.stereotype.Service;
import org.xml.sax.SAXException;

import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class ChannelInfoService {
	private final YoutubeProperties properties;
	private final LatestVideosService latestVideos;

	public ChannelInfoService(YoutubeProperties properties, LatestVideosService latestVideos) {
		this.properties = properties;
		this.latestVideos = latestVideos;
	}

	@McpTool(name = "get_channel_info", description = "Read configured channel identity and recent upload details from its public RSS feed")
	public String channelInfoTool()
			throws IOException, InterruptedException, ParserConfigurationException, SAXException {
		return getChannelInfo();
	}

	@McpResource(uri = "youtube://channels", name = "configured_youtube_channels", description = "Configured channel identities and recent upload details from public RSS feeds")
	public String channelInfoResource()
			throws IOException, InterruptedException, ParserConfigurationException, SAXException {
		return getChannelInfo();
	}

	public String getChannelInfo()
			throws IOException, InterruptedException, ParserConfigurationException, SAXException {
		return getChannelInfoData().stream()
				.map(ChannelInfo::toDisplayText)
				.collect(Collectors.joining("\n\n"));
	}

	public List<ChannelInfo> getChannelInfoData()
			throws IOException, InterruptedException, ParserConfigurationException, SAXException {
		List<ChannelInfo> result = new java.util.ArrayList<>();
		for (YoutubeProperties.Channel channel : properties.channels()) {
			LatestVideosService.ChannelFeed feed = latestVideos.getChannelFeed(channel);
			LatestVideosService.Video latest = feed.videos().isEmpty() ? null : feed.videos().get(0);
			result.add(new ChannelInfo(feed.configuredName(), feed.channelId(), feed.title(), feed.author(),
					feed.channelUrl(), feed.feedUrl(), feed.videos().size(),
					latest == null ? "No recent upload in RSS feed" : latest.title(),
					latest == null ? "" : latest.publishedAt()));
		}
		return List.copyOf(result);
	}

	public record ChannelInfo(String configuredName, String id, String title, String author,
							   String channelUrl, String rssFeedUrl, int recentVideoCount,
							   String latestVideoTitle, String latestPublishedAt) {
		public String toDisplayText() {
			return "Configured name: " + configuredName + "\n"
					+ "Channel title: " + title + "\n"
					+ "Feed author: " + author + "\n"
					+ "Channel ID: " + id + "\n"
					+ "Channel URL: " + channelUrl + "\n"
					+ "RSS feed: " + rssFeedUrl + "\n"
					+ "Recent RSS videos: " + recentVideoCount + "\n"
					+ "Latest video: " + latestVideoTitle + "\n"
					+ "Published: " + latestPublishedAt;
		}
	}
}
