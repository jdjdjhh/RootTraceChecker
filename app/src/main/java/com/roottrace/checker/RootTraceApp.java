package com.roottrace.checker;

import android.app.Application;

import com.google.android.material.color.DynamicColors;

public class RootTraceApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        DynamicColors.applyToActivitiesIfAvailable(this);
    }
}
