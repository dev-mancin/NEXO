package com.nexo.app;

import android.app.Application;

import androidx.appcompat.app.AppCompatDelegate;

import com.nexo.app.api.RetrofitClient;
import com.nexo.app.util.Ui;

public class NexoApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        RetrofitClient.init(this);
        Ui.applyTheme(RetrofitClient.session().getThemeMode());
    }
}
