# Events System Configuration

This folder contains custom event configurations for the CrisStealCore plugin.

## Event Structure

Each event is defined in its own `.yml` file. The event name is derived from the file name (e.g., `blood-moon.yml` = event name `blood-moon`).

### Configuration Options

```yaml
# Enable or disable this event (default: true)
enabled: true

# Duration in seconds (default: 300)
duration: 600

# Messages displayed when event starts/ends
messages:
  start:
    - "Message line 1"
    - "Message line 2"
  end:
    - "Event has ended!"
  interval: # Optional: Periodically displayed messages
    - "Reminder message %time_left%"
  interval-seconds: 120 # How often to show interval messages (0 = disabled)

# Worlds where this event is valid (empty = all worlds)
valid-worlds: 
  - "world"
  - "world_nether"

# Bossbar
bossbar:
  enabled: true  # Enable or disable bossbar for this event
  color: "RED"  # BossBar color: BLUE, GREEN, PINK, PURPLE, RED, WHITE, YELLOW
  text: "&4&lMessage &7- &c%time_left%"  # BossBar text (supports color codes)
  # Time format placeholders: %hours%, %minutes%, %seconds%, %h%, %m%, %s%
  # %time_left% uses the format below, %time_left_raw% shows seconds only
  time-format: "%m%m %s%s"  # Format: "15m 30s" example

# Commands to execute when event starts/ends (executed as console)
commands:
  start:
    - "time set night"
    - "weather thunder"
  end:
    - "time set day"
    - "weather clear"

# Visual and audio effects when event starts
effects:
  particle: "SMOKE_LARGE"  # Particle effect name
  sound: "ENTITY_WITHER_SPAWN"  # Sound effect name

# Multipliers for various game mechanics
multipliers:
  lifesteal: 2.0          # Hearts stolen on kill (default: 1.0)
  mob-drops: 1.5          # Drop chances from mobs (default: 1.0)
  player-kill-drops: 1.5  # Drop chances from player kills (default: 1.0)
  mob-health: 1.2         # Mob maximum health (default: 1.0)
  mob-damage: 1.3         # Mob damage dealt (default: 1.0)
```

### Examples

See the included event files:
- `blood-moon.yml` - Double lifesteal, increased mob difficulty
- `peace-time.yml` - Reduced lifesteal by 50%
- `double-drops.yml` - Doubled drop chances
- `darkness-night.yml` - Sets night time and increases mob difficulty
- `chaos-mode.yml` - Random chaos with extreme multipliers
- `rainbow-blessing.yml` - Positive effects and increased drops
- `void-storm.yml` - Dangerous void mechanics
- `disabled-example.yml` - Example of a disabled event

## Commands

```
/criscoreadmin event start <event-name>  - Start an event
/criscoreadmin event stop <event-name>   - Stop an event manually
/criscoreadmin event pause <event-name>  - Pause a running event
/criscoreadmin event resume <event-name> - Resume a paused event
/criscoreadmin event list                - List all events and their status
```

## Placeholders

Available PlaceholderAPI placeholders:
- `%criscore_active_event%` - List of active events
- `%criscore_active_event_count%` - Number of active events
- `%criscore_event_time_<event>%` - Time remaining for specific event
- `%criscore_event_active_<event>%` - Whether specific event is active (Yes/No)

## How Events Work

1. Events persist across server restarts via `events-data.yml`
2. Multiple events can run simultaneously
3. Multipliers stack multiplicatively if multiple events are active
4. World restrictions allow server-specific events
5. Messages support color codes and placeholders

