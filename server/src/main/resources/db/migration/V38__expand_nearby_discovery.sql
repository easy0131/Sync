-- Keep historical migrations unchanged; existing accounts start at 500 m.
ALTER TABLE user_privacy_settings DROP CONSTRAINT IF EXISTS user_privacy_radius_check;
UPDATE user_privacy_settings SET discovery_radius_meters = 500;
ALTER TABLE user_privacy_settings
  ALTER COLUMN discovery_radius_meters SET DEFAULT 500,
  ADD CONSTRAINT user_privacy_radius_check CHECK (discovery_radius_meters IN (500, 1000));
