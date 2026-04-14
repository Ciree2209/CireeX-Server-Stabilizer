# CireeX Server Stabilizer

A specialized performance optimization and stabilization plugin for Minecraft 1.8.8 servers. Designed to handle high player concurrency with a focus on combat consistency and resource management.

## Key Features

### Combat Optimization
*   **Packet Priority Engine:** Prioritizes combat-critical packets (hits, velocity, damage) over cosmetic ones during server load.
*   **Jitter Normalization:** Smooths out player movement and position packets to maintain combo consistency.
*   **Hit Timing Monitor:** Verifies entity interactions against tick timing to reduce "missed hits" during MSPT spikes.
*   **Velocity Smoothing:** Manages physics calculations for large-scale knockback events.

### Resource Management
*   **Entity & Mob Stacking:** Intelligent stacking logic that respects gameplay mechanics.
*   **Chunk & World Optimization:** Reduces the load of inactive world shards and optimizes chunk ticking.
*   **Item Optimizer:** Combat-aware floor cleanup that avoids clearing items during active fights.
*   **Plugin Budgets:** Assigns priority levels to other plugins and throttles their resource usage when the server is struggling.

### Performance Analytics
*   **Pattern-Based Prediction:** Logs historical performance data (TPS/Players) to anticipate peak hours and pre-throttle non-essential systems.
*   **GC & MSPT Monitoring:** Real-time tracking of Garbage Collection pauses and Milliseconds Per Tick.
*   **Spike Detection:** Identifies and logs the cause of sudden performance drops.
*   **Network Heatmaps:** Visualizes areas with the highest networking and physics load.

### Adaptive Systems
*   **Variable Tick Intervals:** Dynamically adjusts the execution frequency of background tasks based on available CPU headroom.
*   **Fail-Safe Monitor:** Automatically resets or adjusts system thresholds if performance degrades critically.

---

## Commands

| Command | Description |
| :--- | :--- |
| `/stabilizer status` | View real-time server health and performance metrics. |
| `/stabilizer profile` | Profile current MSPT and identify resource-heavy components. |
| `/stabilizer heatmap` | Display areas with high entity or packet density. |
| `/stabilizer autotune` | Toggle the adaptive threshold adjustment system. |
| `/stabilizer failsafe` | Instantly reset all throttles and filters to safe defaults. |
| `/stabilizer reload` | Reload configuration and restart all services. |

*Use `/stabilizer` for a full list of over 30 subcommands.*

---

## Installation

1.  Place the `.jar` file in your server's `/plugins` directory.
2.  Restart the server to generate the default configuration.
3.  Modify `config.yml` specifically for your hardware profile if necessary.

**Supported Version:** Minecraft 1.8.8 (Spigot/Paper). Uses NMS and JVM-specific monitoring features.

---
Developed for high-performance PvP environments.
Part of the CireeX Suite.
