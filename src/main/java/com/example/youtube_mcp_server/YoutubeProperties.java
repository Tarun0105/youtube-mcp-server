package com.example.youtube_mcp_server;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;
import java.util.List;

@ConfigurationProperties(prefix = "youtube")
public record YoutubeProperties(Path watchHistoryFile, List<Channel> channels) {
	public YoutubeProperties {
		watchHistoryFile = watchHistoryFile == null ? Path.of("data", "watch-history.txt") : watchHistoryFile;
		channels = channels == null ? List.of() : List.copyOf(channels);

		if (channels.isEmpty()) {
			throw new IllegalArgumentException("Configure at least one YouTube channel under youtube.channels");
		}
		if (channels.size() > 50) {
			throw new IllegalArgumentException("Configure no more than 50 YouTube channels");
		}
		for (Channel channel : channels) {
			if (channel.name() == null || channel.name().isBlank() || channel.id() == null
					|| !channel.id().matches("UC[A-Za-z0-9_-]{22}")) {
				throw new IllegalArgumentException("Each YouTube channel needs a name and a valid 24-character channel ID");
			}
		}
		long uniqueNames = channels.stream().map(channel -> channel.name().toLowerCase()).distinct().count();
		long uniqueIds = channels.stream().map(Channel::id).distinct().count();
		if (uniqueNames != channels.size() || uniqueIds != channels.size()) {
			throw new IllegalArgumentException("Configured YouTube channel names and IDs must be unique");
		}
	}

	public Channel defaultChannel() {
		return channels.get(0);
	}

	public Channel channelNamed(String name) {
		if (name == null || name.isBlank()) {
			return defaultChannel();
		}
		return channels.stream()
				.filter(channel -> channel.name().equalsIgnoreCase(name.trim()))
				.findFirst()
				.orElseThrow(() -> new IllegalArgumentException("Unknown configured YouTube channel: " + name));
	}

	public record Channel(String name, String id) {
	}
}
