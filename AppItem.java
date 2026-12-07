package com.minimal.carlauncher;

public class AppItem {
    public final String label;
    public final String packageName;
    public final String activityName;

    public AppItem(String label, String packageName, String activityName) {
        this.label = label;
        this.packageName = packageName;
        this.activityName = activityName;
    }
}
