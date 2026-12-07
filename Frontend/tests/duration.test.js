import assert from "node:assert/strict";
import test from "node:test";
import {
  formatDurationFromSeconds,
  formatDurationInput,
  formatDurationLabel,
  formatDurationStorage,
  isValidDurationInput,
  parseDurationSeconds,
  updateDurationPart,
} from "../src/utils/duration.js";

test("duration input parses hours, minutes, and seconds while preserving legacy minute values", () => {
  assert.equal(parseDurationSeconds("1:02:30"), 3750);
  assert.equal(parseDurationSeconds("1h 2m 30s"), 3750);
  assert.equal(parseDurationSeconds("125"), 7500);
  assert.equal(formatDurationInput("125 min"), "2:05:00");
  assert.equal(formatDurationStorage("1:02:30"), "1h 2m 30s");
});

test("duration fields reject out-of-range minutes and seconds", () => {
  assert.equal(isValidDurationInput("1:02:30"), true);
  assert.equal(isValidDurationInput("0:60:00"), false);
  assert.equal(isValidDurationInput("0:00:00"), false);
  assert.equal(updateDurationPart("1:02:00", 2, "30"), "1:02:30");
});

test("duration previews display hours and minutes without seconds", () => {
  assert.equal(formatDurationLabel("1:02:30"), "1h 2m");
  assert.equal(formatDurationLabel("45 min"), "45m");
  assert.equal(formatDurationFromSeconds(3661), "1h 1m");
});
