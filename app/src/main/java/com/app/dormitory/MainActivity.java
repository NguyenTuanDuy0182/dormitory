package com.app.dormitory;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.ActivityMainBinding;
import com.app.dormitory.feature.ops.auth.AuthViewModel;
import com.app.dormitory.feature.ops.auth.LoginActivity;
import com.app.dormitory.feature.ops.ui.ManagementFragment;
import com.app.dormitory.feature.residence.ui.BookingFragment;
import com.app.dormitory.feature.residence.ui.ProfileFragment;

public class MainActivity extends AppCompatActivity {

    public static final int TAB_HOME = 0;
    public static final int TAB_BOOKING = 1;
    public static final int TAB_PROFILE = 2;

    private static final String TAG_HOME = "tab_home";
    private static final String TAG_BOOKING = "tab_booking";
    private static final String TAG_PROFILE = "tab_profile";
    private static final String KEY_SELECTED_TAB = "selected_tab";

    private ActivityMainBinding binding;
    private AuthViewModel authViewModel;
    private SessionManager sessionManager;
    private int currentTab = TAB_HOME;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        sessionManager = new SessionManager(this);

        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        binding.navHome.setOnClickListener(v -> selectTab(TAB_HOME));
        binding.navBooking.setOnClickListener(v -> selectTab(TAB_BOOKING));
        binding.navProfile.setOnClickListener(v -> selectTab(TAB_PROFILE));

        if (savedInstanceState != null) {
            currentTab = savedInstanceState.getInt(KEY_SELECTED_TAB, TAB_HOME);
        }
        selectTab(currentTab);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_SELECTED_TAB, currentTab);
    }

    public void selectTab(int tabIndex) {
        currentTab = tabIndex;

        Fragment homeFragment = getSupportFragmentManager().findFragmentByTag(TAG_HOME);
        Fragment bookingFragment = getSupportFragmentManager().findFragmentByTag(TAG_BOOKING);
        Fragment profileFragment = getSupportFragmentManager().findFragmentByTag(TAG_PROFILE);

        FragmentTransaction tx = getSupportFragmentManager().beginTransaction();

        if (homeFragment != null) tx.hide(homeFragment);
        if (bookingFragment != null) tx.hide(bookingFragment);
        if (profileFragment != null) tx.hide(profileFragment);

        if (tabIndex == TAB_HOME) {
            if (homeFragment == null) {
                homeFragment = new ManagementFragment();
                tx.add(R.id.fragment_container, homeFragment, TAG_HOME);
            } else {
                tx.show(homeFragment);
            }
        } else if (tabIndex == TAB_BOOKING) {
            if (bookingFragment == null) {
                bookingFragment = new BookingFragment();
                tx.add(R.id.fragment_container, bookingFragment, TAG_BOOKING);
            } else {
                tx.show(bookingFragment);
            }
        } else {
            if (profileFragment == null) {
                profileFragment = new ProfileFragment();
                tx.add(R.id.fragment_container, profileFragment, TAG_PROFILE);
            } else {
                tx.show(profileFragment);
            }
        }

        tx.commit();
        updateBottomNavUI(tabIndex);
    }

    private void updateBottomNavUI(int tabIndex) {
        int activeColor = ContextCompat.getColor(this, R.color.primary_blue);
        int inactiveColor = ContextCompat.getColor(this, R.color.nav_inactive);

        applyNavItemStyle(binding.iconNavHome, binding.labelNavHome, tabIndex == TAB_HOME, activeColor, inactiveColor);
        applyNavItemStyle(binding.iconNavBooking, binding.labelNavBooking, tabIndex == TAB_BOOKING, activeColor, inactiveColor);
        applyNavItemStyle(binding.iconNavProfile, binding.labelNavProfile, tabIndex == TAB_PROFILE, activeColor, inactiveColor);
    }

    private void applyNavItemStyle(ImageView icon, TextView label, boolean active, int activeColor, int inactiveColor) {
        int color = active ? activeColor : inactiveColor;
        ImageViewCompat.setImageTintList(icon, ColorStateList.valueOf(color));
        label.setTextColor(color);
        label.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
    }

    public void signOutAndGoToLogin() {
        authViewModel.signOut();
        sessionManager.clear();
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
