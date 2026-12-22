# 1.0.0-rc.23

## Highlights

- Optional freecam collision
  - Keep the camera out of blocks while you fly
- Slash commands show in replays
  - Login passwords stay hidden
- Exported videos are named after the project
  - No more renaming files by hand

## Added

- Optional freecam collision keeps the camera out of blocks.

## Changed

- Exported videos are named after the project.
- Easing "Auto" is now "Linear" and "Hold" is now "Cut".

## Fixed

- Clips can be added from the library while it's loading.
- Title text updates in the preview as you type.
- Players and mobs move smoothly at every playback speed.
- Camera no longer jitters while paused or playing in reverse.
- Freecam no longer starts zoomed in when a recording starts.
- Slash commands typed in chat show in replays.
  - Passwords for login commands stay hidden.
- Opening a dialog while flying the freecam frees the mouse.
  - Moving the mouse no longer turns the camera behind dialogs.
  - A held Shift no longer sinks the camera behind shortcuts.

# 1.0.0-rc.22

## Highlights

- VideoToolbox H.264 and HEVC encoders
  - Faster exporting on macOS!
- Your voice gets its own track with Simple Voice Chat and PolyPlus
  - Mute, adjust or edit your own voice separately from everyone else's
- Momentum easing, plus eased keyframes that glide into and out of player view
  - Smoother cinematic shots without extra keyframes
- Pause and Cancel recording straight from the pause menu
  - Skip the boring parts or scrap a bad take without leaving the game
- Export settings now live in the editor
  - Tweak your export right where you edit, no digging through the mod config
- Smooth camera at every playback speed
  - Slowed down and sped up shots no longer stutter

## Added

- Pause and Cancel buttons beside Record in the pause menu.
- Momentum easing keeps the camera moving at path ends.
- Eased camera keyframes glide into and out of player view.
- VideoToolbox H.264 and HEVC encoders on macOS.
- Thumbnails are captured while recording.
- Library shows the world name next to a recording's length.
- Tick marks on the timeline ruler when zoomed in.
- Your voice gets its own track (Simple Voice Chat, PolyPlus).
- OofMod sounds are recorded and play in replays.
- Replays show trade, command block and statistics screens.

## Changed

- Auto encoder updates when container, color or size changes.
- Shuttling the other way at speed halves it before reversing.
- Export settings moved from the mod config to the editor.
- Timeline camera lane uses the theme accent color.
- Error messages show your home folder as `~`.
- Failed part joins show the last ffmpeg log line.
- Preview slows down after lag spikes instead of skipping.
- Camera moves smoothly at every playback speed.
- Window title no longer shows export or ffmpeg install progress.

## Fixed

- Preview world sounds no longer carry across cuts (1.21+).
- Non-continuous exported clips no longer play lead in sounds.
- Hidden HUD exports on 1.8.9 draw screens correctly.
- Preview no longer shows a stale image before first frame.
- Camera keyframes can't go on a clip's last, unplayable tick.
- Deleting a clip also removes its markers.
- Clips made of paused pieces can be deleted.
- Thumbnails move or delete along with their recording.
- Timebase mismatch when joining exported clips.
- Preview trade offers go to the replayed villager screen.
- Replays open and close the recipe book when it was toggled.
- Enchanting table book lines up in the editor preview.
