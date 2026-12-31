// The same rules as core/Xp.kt in the app. Change both together.
export const DAY = 86_400_000;
const TEHRAN = 3.5 * 3_600_000;
export const WAKES_PER_DAY = 2;

/** Days since 1970 on the Tehran calendar, which has had no daylight saving since 2022. */
export const dayOf = (ms) => Math.floor((ms + TEHRAN) / DAY);

/** The day number of the Saturday that starts the week. Day 0 was a Thursday. */
export const weekOf = (day) => day - ((day + 5) % 7);

/** [levels] is the difficulty, 1 to 3, of each mission that was done. */
export function points(snoozes, levels) {
  const missions = levels.slice(0, 5).reduce((sum, level) => sum + 10 * level, 0);
  return 50 + missions + (snoozes === 0 ? 20 : 0);
}
