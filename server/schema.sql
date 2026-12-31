CREATE TABLE IF NOT EXISTS players (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  token_hash TEXT NOT NULL UNIQUE,
  nickname TEXT NOT NULL,
  avatar INTEGER NOT NULL DEFAULT 0,
  created_at INTEGER NOT NULL,
  -- Set by hand to take a bad name off the board.
  hidden INTEGER NOT NULL DEFAULT 0,
  xp INTEGER NOT NULL DEFAULT 0,
  wakes INTEGER NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS wakes (
  player_id INTEGER NOT NULL,
  started_at INTEGER NOT NULL,
  day INTEGER NOT NULL,
  week INTEGER NOT NULL,
  points INTEGER NOT NULL,
  PRIMARY KEY (player_id, started_at)
);
CREATE INDEX IF NOT EXISTS wakes_day ON wakes (player_id, day);
CREATE TABLE IF NOT EXISTS weekly (
  week INTEGER NOT NULL,
  player_id INTEGER NOT NULL,
  score INTEGER NOT NULL,
  wakes INTEGER NOT NULL,
  PRIMARY KEY (week, player_id)
);
CREATE INDEX IF NOT EXISTS weekly_rank ON weekly (week, score DESC);
