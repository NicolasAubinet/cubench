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
  let ready = 0;
  const window = { NTBridge: {
    orientation() { reads++; return "1,0,0,0"; },
    onReady() { ready++; }
  } };
  runInNewContext(script, {
    window, performance, setTimeout() {},
    document: { getElementById: () => host, createElement: () => player },
    requestAnimationFrame(fn) { frames.set(++id, fn); return id; },
    cancelAnimationFrame(key) { frames.delete(key); }
  });
  return {
    window, player, readyCount: () => ready,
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

test("timed inspection waits for the puzzle to render, even when the page is already painting", async () => {
  const { window, player, readyCount, readsInFourFrames } = liveCube();
  let render;
  player.experimentalCurrentThreeJSPuzzleObject = async () => ({ quaternion: { w: 1, x: 0, y: 0, z: 0 } });
  player.experimentalCurrentVantages = async () => [{
    experimentalNextRenderFinishedCallback(fn) { render = fn; },
    scheduleRender() {}
  }];
  window.ntLiveWaitForRender();
  window.ntLiveState("{}");
  await new Promise(resolve => setImmediate(resolve));
  readsInFourFrames();
  assert.equal(readyCount(), 0);
  render();
  readsInFourFrames();
  assert.equal(readyCount(), 1);
  window.ntLiveState("{}");
  readsInFourFrames();
  assert.equal(readyCount(), 1);
});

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
