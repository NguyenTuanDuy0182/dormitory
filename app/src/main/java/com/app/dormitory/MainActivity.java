package com.app.dormitory;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;

import com.google.firebase.auth.FirebaseAuth;

public class MainActivity extends AppCompatActivity {

    public static final int TAB_HOME = 0;
    public static final int TAB_BOOKING = 1;
    public static final int TAB_PROFILE = 2;

    private static final String TAG_HOME = "tab_home";
    private static final String TAG_BOOKING = "tab_booking";
    private static final String TAG_PROFILE = "tab_profile";
    private static final String KEY_SELECTED_TAB = "selected_tab";

    private int currentTab = TAB_HOME;

    private ImageView iconHome, iconBooking, iconProfile;
    private TextView labelHome, labelBooking, labelProfile;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        LinearLayout navHome = findViewById(R.id.nav_home);
        LinearLayout navBooking = findViewById(R.id.nav_booking);
        LinearLayout navProfile = findViewById(R.id.nav_profile);

        iconHome = findViewById(R.id.icon_nav_home);
        iconBooking = findViewById(R.id.icon_nav_booking);
        iconProfile = findViewById(R.id.icon_nav_profile);

        labelHome = findViewById(R.id.label_nav_home);
        labelBooking = findViewById(R.id.label_nav_booking);
        labelProfile = findViewById(R.id.label_nav_profile);

        navHome.setOnClickListener(v -> selectTab(TAB_HOME));
        navBooking.setOnClickListener(v -> selectTab(TAB_BOOKING));
        navProfile.setOnClickListener(v -> selectTab(TAB_PROFILE));

        if (savedInstanceState != null) {
            currentTab = savedInstanceState.getInt(KEY_SELECTED_TAB, TAB_HOME);
        }
        selectTab(currentTab);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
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

        applyNavItemStyle(iconHome, labelHome, tabIndex == TAB_HOME, activeColor, inactiveColor);
        applyNavItemStyle(iconBooking, labelBooking, tabIndex == TAB_BOOKING, activeColor, inactiveColor);
        applyNavItemStyle(iconProfile, labelProfile, tabIndex == TAB_PROFILE, activeColor, inactiveColor);
    }

    private void applyNavItemStyle(ImageView icon, TextView label, boolean active, int activeColor, int inactiveColor) {
        int color = active ? activeColor : inactiveColor;
        ImageViewCompat.setImageTintList(icon, ColorStateList.valueOf(color));
        label.setTextColor(color);
        label.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
    }

    public void signOutAndGoToLogin() {
        FirebaseAuth.getInstance().signOut();
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
