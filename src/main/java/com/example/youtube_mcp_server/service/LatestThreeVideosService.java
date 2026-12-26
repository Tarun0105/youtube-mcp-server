package com.example.youtube_mcp_server.service;

import org.springaicommunity.mcp.annotation.McpResource;
import org.springaicommunity.mcp.annotation.McpTool;
import org.springaicommunity.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.List;

@Service
public class LatestThreeVideosService {
	private final LatestVideosService latestVideos;

	public LatestThreeVideosService(LatestVideosService latestVideos) {
		this.latestVideos = latestVideos;
	}

	@McpTool(name = "latest_three_videos", description = "Fetch the latest three videos from a configured channel's public RSS feed")
	public String getLatestThreeVideos(
			@McpToolParam(description = "Configured channel name; defaults to the first YAML channel", required = false) String channelName)
			throws IOException, InterruptedException, javax.xml.parsers.ParserConfigurationException, org.xml.sax.SAXException {
		return LatestVideosService.formatVideos(latestVideos.getLatestVideos(3, channelName));
	}

	@McpResource(uri = "youtube://latest-three", name = "latest_three_videos_resource", description = "The latest three videos from the default configured YouTube channel")
	public String latestThreeVideosResource()
			throws IOException, InterruptedException, javax.xml.parsers.ParserConfigurationException, org.xml.sax.SAXException {
		return LatestVideosService.formatVideos(latestVideos.getLatestVideos(3));
	}
}
