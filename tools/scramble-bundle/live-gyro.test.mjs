import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import test from "node:test";
import { runInNewContext } from "node:vm";

const page = new URL("../../nanotimer/src/main/assets/scramble/live.html", import.meta.url);
const script = readFileSync(page, "utf8").match(/<script>([\s\S]*?)<\/script>/)[1];

function liveCube() {
  const frames = new Map();
  let id = 0;
  let reads = 0;
  const host = { clientWidth: 300, clientHeight: 300, appendChild() {} };
  const player = { experimentalModel: { twistySceneModel: { orbitCoordinatesRequest: { set() {} } } } };
  const window = { NTBridge: { orientation() { reads++; return "1,0,0,0"; } } };
  runInNewContext(script, {
    window, performance, setTimeout() {},
    document: { getElementById: () => host, createElement: () => player },
    requestAnimationFrame(fn) { frames.set(++id, fn); return id; },
    cancelAnimationFrame(key) { frames.delete(key); }
  });
  return {
    window,
    readsInFourFrames() {
      const before = reads;
      for (let i = 0; i < 4; i++) {
        const pending = [...frames.values()];
        frames.clear();
        pending.forEach(fn => fn());
      }
      return reads - before;
    }
  };
}

test("gyro enabled before a slow first scramble starts polling when the cube appears", () => {
  const { window, readsInFourFrames } = liveCube();
  window.ntLiveGyro(true);
  assert.equal(readsInFourFrames(), 0);
  window.ntLiveState("{}");
  assert.equal(readsInFourFrames(), 2);
  window.ntLiveState("{}");
  assert.equal(readsInFourFrames(), 2);
});

test("pausing before the first scramble keeps the gyro off until resume", () => {
  const { window, readsInFourFrames } = liveCube();
  window.ntLiveGyro(true);
  window.ntLiveGyro(false);
  window.ntLiveState("{}");
  assert.equal(readsInFourFrames(), 0);
  window.ntLiveGyro(true);
  assert.equal(readsInFourFrames(), 2);
  window.ntLiveGyro(false);
  assert.equal(readsInFourFrames(), 0);
});
