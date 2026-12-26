# YouTube MCP Server

A minimal Spring Boot MCP server that exposes configurable YouTube channel feeds over Streamable HTTP at `/mcp`. All YouTube data is read from public channel RSS feeds; no API key or OAuth credential is required.

## Requirements

- JDK 21 or newer
- Node.js and npm for MCP Inspector

## Configuration

Edit `src/main/resources/application.yaml` to add, remove, or rename channels and set the local watch-history path:

```yaml
youtube:
  watch-history-file: ${YOUTUBE_WATCH_HISTORY_FILE:./data/watch-history.txt}
  channels:
    - name: vibe_addictor
      id: UCdHIDxDWiZRKH7r-b992wGg
```

Single-channel tools default to the first entry in `youtube.channels`. The latest-video tools accept a configured `channelName` where appropriate. Set `YOUTUBE_WATCH_HISTORY_FILE` to change the persistent watch-history path.

## Architecture and RSS limits

The application class only starts Spring Boot. The six MCP service classes live under `src/main/java/com/example/youtube_mcp_server/service/`:

- `LatestThreeVideosService` — latest three RSS videos and a latest-three resource.
- `LatestVideosService` — configurable count from 1 to 15; parses the public Atom feed and centralizes RSS retrieval.
- `ChannelInfoService` — configured channel identity, feed metadata, and recent upload details.
- `PlaylistService` — returns each channel's RSS upload feed and recent entries. YouTube channel RSS does not expose playlist collections.
- `ChannelComparisonService` — compares the number of entries and latest publication dates returned by each channel feed.
- `UnwatchedVideosService` — filters up to 15 recent RSS videos using persistent local watch history and provides `mark_video_as_watched`.

RSS feeds expose up to 15 recent uploads. Channel statistics, full playlist collections, and older video history are not available from this RSS feed, so those details are not returned. RSS requests use no YouTube Data API quota.

`compare_channels` needs at least two configured channels. With only `vibe_addictor` configured, it returns a clear message instead of making an unusable comparison.

## Run

From the project directory:

```bash
./gradlew bootRun
```

If the default Gradle cache is not writable in this environment, use:

```bash
GRADLE_USER_HOME=/tmp/youtube-mcp-gradle ./gradlew bootRun
```

Keep the server terminal running. Its MCP endpoint is:

```text
http://localhost:8080/mcp
```

## Test with MCP Inspector

In a second terminal, run:

```bash
npx --yes @modelcontextprotocol/inspector \
  --server-url http://localhost:8080/mcp \
  --transport http
```

In Inspector, connect and use these tabs:

- **Tools:** `latest_three_videos`, `latest_videos`, `get_channel_info`, `get_playlists`, `compare_channels`, `get_unwatched_videos`, and `mark_video_as_watched`.
- **Resources:** `youtube://latest-three`, `youtube://channels`, `youtube://playlists`, and `youtube://watch-history`.
- **Prompts:** `latest_videos_digest`, `compare_youtube_channels`, and `review_unwatched_videos`.
