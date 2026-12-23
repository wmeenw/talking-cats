# Talking Cats

The cats from [Pink Office](https://github.com/wmeenw/pink-office) get a voice. Pink Office shows Claude Code agents as pixel cats at their desks. This Java program listens to the office and says out loud when a cat starts working, finishes, or needs your answer, so you can look away from the screen.

[![Pixel cats at their desks in Pink Office, one of them asks: Meow? I need your answer.](docs/preview.png)](https://cdn.jsdelivr.net/gh/wmeenw/talking-cats@main/docs/talking-cats.mp4)

[▶ Watch with sound](https://cdn.jsdelivr.net/gh/wmeenw/talking-cats@main/docs/talking-cats.mp4) (27 seconds, a scripted demo scene)

```
🐱 debugger: I smell a bug.
🐱 coder: Meow? I need your answer.
🐱 reviewer: Review is done. I have opinions.
```

Every role has its own voice, made with [ElevenLabs](https://elevenlabs.io) and its official [Java SDK](https://github.com/elevenlabs/elevenlabs-java).

## Run it

You need Java 17+, Maven and an ElevenLabs API key. The key is read from the `ELEVENLABS_API_KEY` environment variable; don't put it in the code.

```
mvn package
java -jar target/talking-cats.jar --demo
```

`--demo` plays a short scene without the office. Without a key the cats only write their lines.

To hear your real agents, open Pink Office in Claude Code (`/office-browser`) and run:

```
java -jar target/talking-cats.jar
```

If the office uses another port, set `PINK_OFFICE_PORT`. Stop the program with Ctrl+C.

## How it works

1. `OfficeFeed` reads the office's local event stream (`http://localhost:4747/events`).
2. `OfficeWatcher` compares each snapshot with the previous one and turns the changes into phrases.
3. `Voice` sends the phrase over the ElevenLabs text-to-speech WebSocket and passes on the audio chunk by chunk.
4. `Speaker` plays each chunk as soon as it arrives, so a cat starts talking before the whole phrase is ready.
5. `Cats` saves the finished phrase in `~/.cache/talking-cats`. Next time it plays from disk and costs no credits.

Good to know:

- **Your work stays private.** Only the fixed phrases from `Role.java` are sent to ElevenLabs, never task descriptions, file names or code.
- **It is made for the free plan.** All phrases together are under 1,000 characters, and each is generated once per voice. Only premade voices are used, because the free plan can't use Voice Library voices through the API.
- **Cats don't interrupt each other.** Phrases are played one at a time. If more than five are waiting, new ones are dropped.

## Tests

`mvn test` needs no key: the WebSocket client is tested against a local stand-in server.

## Made with Claude

The idea is mine. The code, tests and this README were written with [Claude Code](https://claude.com/claude-code).

## License

MIT
