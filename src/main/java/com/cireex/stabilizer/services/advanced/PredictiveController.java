package com.cireex.stabilizer.services.advanced;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import com.cireex.stabilizer.data.PerformanceData;
import org.bukkit.Bukkit;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * learns performance patterns and pre-optimizes before peak hour lag sets in
 */
public class PredictiveController implements StabilizerService {

    private final StabilizerPlugin plugin;

    private final Map<Integer, HourlyStats> hourlyAverages = new ConcurrentHashMap<>();

    private final Map<Integer, DayStats> dailyAverages = new ConcurrentHashMap<>();

    private final LinkedList<PerformanceSnapshot> recentHistory = new LinkedList<>();
    private static final int MAX_HISTORY_SIZE = 288;

private boolean enabled;
    private int historyDays;
    private int preThrottleMinutes;

private boolean predictionActive = false;
    private long lastPredictionTime = 0;

    public PredictiveController(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        enabled = plugin.getConfig().getBoolean("prediction.enabled", true);

        if (!enabled) {
            plugin.getLogger().info("Predictive control disabled in config");
            return;
        }

        historyDays = plugin.getConfig().getInt("prediction.history-days", 7);
        preThrottleMinutes = plugin.getConfig().getInt("prediction.pre-throttle-minutes", 5);

        plugin.getLogger().info("Starting predictive controller (" + historyDays + " day history)...");

        for (int hour = 0; hour < 24; hour++) {
            hourlyAverages.put(hour, new HourlyStats());
        }

        for (int day = 1; day <= 7; day++) {
            dailyAverages.put(day, new DayStats());
        }

        Bukkit.getScheduler().runTaskTimer(plugin, this::collectPerformanceData, 6000L, 6000L);
        Bukkit.getScheduler().runTaskTimer(plugin, this::runPredictionEngine, 1200L, 1200L);
    }

    @Override
    public void disable() {
        hourlyAverages.clear();
        dailyAverages.clear();
        recentHistory.clear();
    }

    @Override
    public void reload() {
        historyDays = plugin.getConfig().getInt("prediction.history-days", 7);
        preThrottleMinutes = plugin.getConfig().getInt("prediction.pre-throttle-minutes", 5);
    }

    private void collectPerformanceData() {
        PerformanceData data = plugin.getPerformanceMonitor().getLatestData();

        Calendar cal = Calendar.getInstance();
        int hour = cal.get(Calendar.HOUR_OF_DAY);
        int dayOfWeek = cal.get(Calendar.DAY_OF_WEEK);
        int playerCount = Bukkit.getOnlinePlayers().size();

        PerformanceSnapshot snapshot = new PerformanceSnapshot(
                System.currentTimeMillis(),
                data.getTps(),
                data.getMspt(),
                playerCount,
                hour,
                dayOfWeek);

        recentHistory.add(snapshot);
        if (recentHistory.size() > MAX_HISTORY_SIZE) {
            recentHistory.removeFirst();
        }

        HourlyStats hourStats = hourlyAverages.get(hour);
        hourStats.addSample(data.getTps(), data.getMspt(), playerCount);

        DayStats dayStats = dailyAverages.get(dayOfWeek);
        dayStats.addSample(data.getTps(), data.getMspt());
    }

    private void runPredictionEngine() {
        if (!enabled) {
            return;
        }

        Calendar cal = Calendar.getInstance();
        int currentHour = cal.get(Calendar.HOUR_OF_DAY);
        int currentMinute = cal.get(Calendar.MINUTE);
        int futureHour = currentHour;

        int totalMinutes = currentMinute + preThrottleMinutes;
        if (totalMinutes >= 60) {
            futureHour = (currentHour + 1) % 24;
        }

        HourlyStats futureStats = hourlyAverages.get(futureHour);

        if (futureStats.getSampleCount() < 3) {
            return;
        }

        double predictedTPS = futureStats.getAverageTPS();
        int predictedPlayers = (int) futureStats.getAveragePlayerCount();

        double warningTPS = plugin.getConfigManager().getWarningTPS();

        if (predictedTPS < warningTPS && !predictionActive) {
            plugin.getLogger().info(String.format(
                    "Predictive control: Low TPS predicted at %02d:00 (%.2f TPS, %d players) - pre-throttling",
                    futureHour, predictedTPS, predictedPlayers));

            activatePreThrottling();
            predictionActive = true;
            lastPredictionTime = System.currentTimeMillis();

        } else if (predictedTPS >= (warningTPS + 0.2) && predictionActive) {
            plugin.getLogger().info("Predictive control: Performance improvement predicted - releasing pre-throttle");

            deactivatePreThrottling();
            predictionActive = false;
        }
    }

    private void activatePreThrottling() {
        if (plugin.getConfigManager().isDebugEnabled()) {
            plugin.getLogger().info("Pre-throttling activated - adjusting dynamic limits");
        }
    }

    private void deactivatePreThrottling() {
        if (plugin.getConfigManager().isDebugEnabled()) {
            plugin.getLogger().info("Pre-throttling deactivated - restoring normal limits");
        }
    }

    public boolean isPredictionActive() {
        return predictionActive;
    }

    public double getSuggestedCapMultiplier() {
        if (!predictionActive) {
            return 1.0;
        }

        return 0.85;
    }

    public Map<Integer, HourlyStats> getHourlyAverages() {
        return new HashMap<>(hourlyAverages);
    }

    public List<PerformanceSnapshot> getRecentHistory() {
        return new ArrayList<>(recentHistory);
    }

    public double getPredictedNextHourTPS() {
        Calendar cal = Calendar.getInstance();
        int nextHour = (cal.get(Calendar.HOUR_OF_DAY) + 1) % 24;
        HourlyStats stats = hourlyAverages.get(nextHour);
        return stats != null ? stats.getAverageTPS() : 20.0;
    }

    public static class PerformanceSnapshot {
        private final long timestamp;
        private final double tps;
        private final double mspt;
        private final int playerCount;
        private final int hour;
        private final int dayOfWeek;

        public PerformanceSnapshot(long timestamp, double tps, double mspt, int playerCount, int hour, int dayOfWeek) {
            this.timestamp = timestamp;
            this.tps = tps;
            this.mspt = mspt;
            this.playerCount = playerCount;
            this.hour = hour;
            this.dayOfWeek = dayOfWeek;
        }

        public long getTimestamp() {
            return timestamp;
        }

        public double getTps() {
            return tps;
        }

        public double getMspt() {
            return mspt;
        }

        public int getPlayerCount() {
            return playerCount;
        }

        public int getHour() {
            return hour;
        }

        public int getDayOfWeek() {
            return dayOfWeek;
        }
    }

    public static class HourlyStats {
        private double totalTPS = 0;
        private double totalMSPT = 0;
        private int totalPlayerCount = 0;
        private int sampleCount = 0;

        public synchronized void addSample(double tps, double mspt, int playerCount) {
            totalTPS += tps;
            totalMSPT += mspt;
            totalPlayerCount += playerCount;
            sampleCount++;

            if (sampleCount > 100) {
                totalTPS /= 2;
                totalMSPT /= 2;
                totalPlayerCount /= 2;
                sampleCount /= 2;
            }
        }

        public double getAverageTPS() {
            return sampleCount > 0 ? totalTPS / sampleCount : 20.0;
        }

        public double getAverageMSPT() {
            return sampleCount > 0 ? totalMSPT / sampleCount : 0.0;
        }

        public double getAveragePlayerCount() {
            return sampleCount > 0 ? (double) totalPlayerCount / sampleCount : 0.0;
        }

        public int getSampleCount() {
            return sampleCount;
        }
    }

    public static class DayStats {
        private double totalTPS = 0;
        private double totalMSPT = 0;
        private int sampleCount = 0;

        public synchronized void addSample(double tps, double mspt) {
            totalTPS += tps;
            totalMSPT += mspt;
            sampleCount++;
        }

        public double getAverageTPS() {
            return sampleCount > 0 ? totalTPS / sampleCount : 20.0;
        }

        public double getAverageMSPT() {
            return sampleCount > 0 ? totalMSPT / sampleCount : 0.0;
        }
    }
}
