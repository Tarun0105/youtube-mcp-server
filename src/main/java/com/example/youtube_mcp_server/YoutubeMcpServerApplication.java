package com.example.youtube_mcp_server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(YoutubeProperties.class)
public class YoutubeMcpServerApplication {

	public static void main(String[] args) {
		SpringApplication.run(YoutubeMcpServerApplication.class, args);
	}
}
