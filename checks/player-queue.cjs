// Run with node checks/player-queue.cjs. No network or audio is needed.
const vm = require("node:vm");
const assert = require("node:assert/strict");
const html = require("node:fs").readFileSync("app/src/main/assets/player.html", "utf8");
const code = html.split("<script>")[1].split("</script>")[0]
    .replace("VIDEO_ID", "123456_-abc").replace("INITIAL_VOLUME", "35");
let callbacks;
let requested;
const env = {
    URL,
    location: { origin: "https://app.singroom.mic" },
    document: { title: "" },
    setTimeout() { return 1; },
    clearTimeout() {},
    YT: {
        PlayerState: { PLAYING: 1, ENDED: 0, CUED: 5 },
        Player: class {
            constructor(key, options) { callbacks = options.events; }
            cueVideoById(id) { requested = id; }
        }
    }
};
vm.runInNewContext(code, env);
env.onYouTubeIframeAPIReady();
callbacks.onStateChange({ data: 1 });
callbacks.onStateChange({ data: 0 });
assert.equal(env.document.title, "song-ended");
assert.ok(env.cueSong("123456_-xyz"));
assert.equal(requested, "123456_-xyz");
const target = { getVideoUrl: () => "https://www.youtube.com/watch?v=123456_-abc" };
callbacks.onStateChange({ data: 5, target });
assert.equal(env.document.title, "song-loading");
target.getVideoUrl = () => "https://www.youtube.com/watch?v=123456_-xyz";
callbacks.onStateChange({ data: 5, target });
assert.equal(env.document.title, "song-cued:123456_-xyz");
console.log("PASS: queue transition ignores stale video IDs and confirms the requested video.");
