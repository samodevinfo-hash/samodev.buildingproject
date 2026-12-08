# Ads, Billing and WorkManager ship their own consumer rules.
-keep class app.buildlog.maintenance.ReminderWorker { *; }

-dontwarn com.ironsource.**
-dontwarn com.unity3d.ironsourceads.**
-dontwarn com.unity3d.mediation.**
-dontwarn com.iab.omid.**
-keep class com.unity3d.mediation.rewarded.LevelPlayReward { *; }
