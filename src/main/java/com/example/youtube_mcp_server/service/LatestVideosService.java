package com.example.youtube_mcp_server.service;

import com.example.youtube_mcp_server.YoutubeProperties;
import io.modelcontextprotocol.spec.McpSchema.GetPromptResult;
import io.modelcontextprotocol.spec.McpSchema.PromptMessage;
import io.modelcontextprotocol.spec.McpSchema.Role;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import org.springaicommunity.mcp.annotation.McpArg;
import org.springaicommunity.mcp.annotation.McpPrompt;
import org.springaicommunity.mcp.annotation.McpTool;
import org.springaicommunity.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Service;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.io.StringReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Service
public class LatestVideosService {
	public static final int RSS_VIDEO_LIMIT = 15;
	private static final String ATOM_NS = "http://www.w3.org/2005/Atom";
	private static final String YOUTUBE_NS = "http://www.youtube.com/xml/schemas/2015";

	private final YoutubeProperties properties;
	private final HttpClient httpClient = HttpClient.newBuilder()
			.connectTimeout(Duration.ofSeconds(10))
			.build();

	public LatestVideosService(YoutubeProperties properties) {
		this.properties = properties;
	}

	@McpTool(name = "latest_videos", description = "Fetch 1 to 15 recent videos from a configured YouTube channel using its public RSS feed")
	public String latestVideosTool(
			@McpToolParam(description = "Number of videos to retrieve, from 1 to 15", required = true) int count,
			@McpToolParam(description = "Configured channel name; defaults to the first YAML channel", required = false) String channelName)
			throws IOException, InterruptedException, ParserConfigurationException, SAXException {
		return formatVideos(getLatestVideos(count, channelName));
	}

	@McpPrompt(name = "latest_videos_digest", description = "Instructions for retrieving and summarizing recent videos from the public YouTube RSS feed")
	public GetPromptResult latestVideosPrompt(
			@McpArg(name = "count", description = "Number of recent videos to retrieve, from 1 to 15", required = false) Integer count) {
		int requestedCount = count == null ? 3 : count;
		validateCount(requestedCount);
		String instructions = "Call the latest_videos tool with count=" + requestedCount
				+ ". Summarize each result using only the title and publication date provided, include its URL, and recommend which video to watch first.";
		return new GetPromptResult("Summarize recent YouTube videos", List.of(
				new PromptMessage(Role.USER, new TextContent(instructions))));
	}

	public List<Video> getLatestVideos(int count)
			throws IOException, InterruptedException, ParserConfigurationException, SAXException {
		return getLatestVideos(count, properties.defaultChannel().name());
	}

	public List<Video> getLatestVideos(int count, String channelName)
			throws IOException, InterruptedException, ParserConfigurationException, SAXException {
		validateCount(count);
		return getChannelFeed(properties.channelNamed(channelName)).videos().stream()
				.limit(count)
				.toList();
	}

	public ChannelFeed getChannelFeed(YoutubeProperties.Channel channel)
			throws IOException, InterruptedException, ParserConfigurationException, SAXException {
		String feedUrl = rssUrl(channel.id());
		HttpRequest request = HttpRequest.newBuilder(URI.create(feedUrl))
				.timeout(Duration.ofSeconds(20))
				.header("Accept", "application/atom+xml, application/xml, text/xml")
				.GET()
				.build();
		HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
		if (response.statusCode() != 200) {
			throw new IOException("YouTube RSS feed returned HTTP " + response.statusCode());
		}

		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		factory.setNamespaceAware(true);
		factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
		factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
		factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
		factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
		factory.setXIncludeAware(false);
		factory.setExpandEntityReferences(false);

		Element feed = factory.newDocumentBuilder()
				.parse(new InputSource(new StringReader(response.body())))
				.getDocumentElement();
		String feedTitle = childText(feed, ATOM_NS, "title");
		String author = childText(feed, ATOM_NS, "name");
		String channelUrl = channelUrl(feed, channel.id());
		NodeList entries = feed.getElementsByTagNameNS(ATOM_NS, "entry");
		List<Video> videos = new ArrayList<>();
		for (int i = 0; i < entries.getLength() && videos.size() < RSS_VIDEO_LIMIT; i++) {
			Element entry = (Element) entries.item(i);
			String title = childText(entry, ATOM_NS, "title");
			String videoId = childText(entry, YOUTUBE_NS, "videoId");
			String publishedAt = childText(entry, ATOM_NS, "published");
			if (!title.isBlank() && !videoId.isBlank()) {
				videos.add(new Video(videoId, title, videoUrl(videoId), publishedAt));
			}
		}
		return new ChannelFeed(channel.name(), channel.id(), feedTitle, author, channelUrl,
				feedUrl, List.copyOf(videos));
	}

	public static String formatVideos(List<Video> videos) {
		if (videos.isEmpty()) {
			return "No videos were found in the channel RSS feed.";
		}
		List<String> lines = new ArrayList<>();
		for (int i = 0; i < videos.size(); i++) {
			Video video = videos.get(i);
			lines.add((i + 1) + ". " + video.title() + "\nURL: " + video.url() + "\nPublished: " + video.publishedAt());
		}
		return String.join("\n\n", lines);
	}

	private static void validateCount(int count) {
		if (count < 1 || count > RSS_VIDEO_LIMIT) {
			throw new IllegalArgumentException("count must be between 1 and " + RSS_VIDEO_LIMIT + " when using YouTube RSS");
		}
	}

	private static String childText(Element parent, String namespace, String tagName) {
		NodeList nodes = parent.getElementsByTagNameNS(namespace, tagName);
		return nodes.getLength() == 0 ? "" : nodes.item(0).getTextContent().trim();
	}

	private static String channelUrl(Element feed, String channelId) {
		NodeList links = feed.getElementsByTagNameNS(ATOM_NS, "link");
		for (int i = 0; i < links.getLength(); i++) {
			Element link = (Element) links.item(i);
			if ("alternate".equals(link.getAttribute("rel")) && !link.getAttribute("href").isBlank()) {
				return link.getAttribute("href");
			}
		}
		return "https://www.youtube.com/channel/" + channelId;
	}

	private static String rssUrl(String channelId) {
		return "https://www.youtube.com/feeds/videos.xml?channel_id=" + channelId;
	}

	private static String videoUrl(String videoId) {
		return "https://www.youtube.com/watch?v=" + videoId;
	}

	public record Video(String id, String title, String url, String publishedAt) {
	}

	public record ChannelFeed(String configuredName, String channelId, String title, String author,
							   String channelUrl, String feedUrl, List<Video> videos) {
	}
}
