package com.app.dormitory.feature.ops.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.databinding.OpsActivitySplashBinding;

public class SplashActivity extends AppCompatActivity {

    private OpsActivitySplashBinding binding;
    private AuthViewModel authViewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = OpsActivitySplashBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.splashRoot, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        binding.pbSplashLoading.setVisibility(View.VISIBLE);
        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        observeLogoutAndOpenLogin();
        // Force fresh authentication on every app relaunch
        authViewModel.logout();
    }

    private void observeLogoutAndOpenLogin() {
        authViewModel.getLoggedOutEvent().observe(this, loggedOut -> {
            if (Boolean.TRUE.equals(loggedOut)) {
                authViewModel.consumeLoggedOutEvent();
                openLoginScreen();
            }
        });
    }

    private void openLoginScreen() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
