package com.app.dormitory;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.MenuItem;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.core.Constants;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.ActivityMainBinding;
import com.app.dormitory.feature.booking.ui.UtilityHubFragment;
import com.app.dormitory.feature.finance.ui.FinanceHubFragment;
import com.app.dormitory.feature.ops.auth.AuthViewModel;
import com.app.dormitory.feature.ops.auth.LoginActivity;
import com.app.dormitory.feature.ops.ui.ComplaintListFragment;
import com.app.dormitory.feature.ops.ui.ManagementFragment;
import com.app.dormitory.feature.ops.ui.StaffDirectoryFragment;
import com.app.dormitory.feature.residence.ui.BookingFragment;
import com.app.dormitory.feature.residence.ui.ProfileFragment;
import com.app.dormitory.feature.residence.ui.ResidenceHubFragment;
import com.app.dormitory.feature.residence.ui.RoomListFragment;
import com.app.dormitory.feature.residence.ui.StudentDashboardFragment;
import com.app.dormitory.feature.residence.viewmodel.ResidenceViewModel;

public class MainActivity extends AppCompatActivity {

    public static final int TAB_HOME = 0;
    public static final int TAB_BOOKING = 1;
    public static final int TAB_PROFILE = 2;

    private static final String TAG_MANAGEMENT = "tab_management";
    private static final String TAG_BOOKING = "tab_booking";
    private static final String TAG_STUDENT_DASHBOARD = "tab_student_dashboard";
    private static final String TAG_RESIDENCE_HUB = "tab_residence_hub";
    private static final String TAG_ROOM_LIST = "tab_room_list";
    private static final String TAG_FINANCE_HUB = "tab_finance_hub";
    private static final String TAG_UTILITY_HUB = "tab_utility_hub";
    private static final String TAG_COMPLAINTS = "tab_complaints";
    private static final String TAG_STAFF = "tab_staff";
    private static final String TAG_PROFILE = "tab_profile";
    private static final String KEY_SELECTED_ITEM_ID = "selected_item_id";
    private static final String KEY_STUDENT_HAS_ROOM = "student_has_room";
    private static final String KEY_VIEWING_DORM_MAP = "viewing_dorm_map";

    private ActivityMainBinding binding;
    private AuthViewModel authViewModel;
    private boolean isStaffRole;
    private boolean isMaintenanceRole;
    private boolean studentHasRoom;
    private boolean viewingDormMapExplicitly;
    @IdRes
    private int currentItemId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        if (!authViewModel.hasActiveSession()) {
            navigateToLoginClearingBackStack();
            return;
        }

        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        observeAuthEvents();

        String role = SessionManager.getInstance().getRole();
        isMaintenanceRole = Constants.ROLE_MAINTENANCE.equals(role);
        isStaffRole = isStaff(role);
        binding.bottomNavBar.setItemActiveIndicatorEnabled(false);
        binding.bottomNavBar.inflateMenu(isStaffRole ? R.menu.menu_staff : R.menu.menu_student);

        binding.bottomNavBar.setOnItemSelectedListener(item -> handleNavSelection(item.getItemId()));
        binding.bottomNavBar.setOnItemReselectedListener(item -> handleNavSelection(item.getItemId()));

        int defaultItemId = getHomeItemId();
        int initialItemId = defaultItemId;
        if (savedInstanceState != null) {
            initialItemId = savedInstanceState.getInt(KEY_SELECTED_ITEM_ID, defaultItemId);
            studentHasRoom = savedInstanceState.getBoolean(KEY_STUDENT_HAS_ROOM, false);
            viewingDormMapExplicitly = savedInstanceState.getBoolean(KEY_VIEWING_DORM_MAP, false);
        }

        if (!isStaffRole && Constants.ROLE_STUDENT.equals(role)) {
            MenuItem firstTab = binding.bottomNavBar.getMenu().findItem(R.id.nav_booking);
            if (firstTab != null) {
                firstTab.setTitle(studentHasRoom ? R.string.nav_my_room : R.string.nav_booking);
            }
            observeStudentRoomState();
        }

        if (initialItemId == R.id.nav_booking && viewingDormMapExplicitly) {
            openDormMap();
        } else {
            binding.bottomNavBar.setSelectedItemId(initialItemId);
        }
    }

    private void observeStudentRoomState() {
        String uid = SessionManager.getInstance().getUid();
        if (TextUtils.isEmpty(uid)) {
            return;
        }
        ResidenceViewModel residenceViewModel = new ViewModelProvider(this).get(ResidenceViewModel.class);
        residenceViewModel.getCurrentStudentRoomIdState().observe(this, roomId -> {
            boolean hasRoom = !TextUtils.isEmpty(roomId);
            boolean changed = hasRoom != studentHasRoom;
            studentHasRoom = hasRoom;
            MenuItem firstTab = binding.bottomNavBar.getMenu().findItem(R.id.nav_booking);
            if (firstTab != null) {
                firstTab.setTitle(hasRoom ? R.string.nav_my_room : R.string.nav_booking);
            }
            if (currentItemId == R.id.nav_booking && !viewingDormMapExplicitly) {
                if (hasRoom) {
                    showFragment(TAG_STUDENT_DASHBOARD, StudentDashboardFragment.class);
                } else if (changed) {
                    showFragment(TAG_BOOKING, BookingFragment.class);
                }
            }
        });
        residenceViewModel.observeCurrentStudentRoomId(uid);
    }

    private void observeAuthEvents() {
        authViewModel.getLoggedOutEvent().observe(this, loggedOut -> {
            if (Boolean.TRUE.equals(loggedOut)) {
                authViewModel.consumeLoggedOutEvent();
                navigateToLoginClearingBackStack();
            }
        });
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_SELECTED_ITEM_ID, currentItemId);
        outState.putBoolean(KEY_STUDENT_HAS_ROOM, studentHasRoom);
        outState.putBoolean(KEY_VIEWING_DORM_MAP, viewingDormMapExplicitly);
    }

    public void selectTab(int tabIndex) {
        int targetItemId;
        if (tabIndex == TAB_HOME) {
            targetItemId = getHomeItemId();
        } else if (tabIndex == TAB_BOOKING) {
            targetItemId = R.id.nav_booking;
        } else {
            targetItemId = R.id.nav_profile;
        }
        if (binding.bottomNavBar.getSelectedItemId() == targetItemId) {
            handleNavSelection(targetItemId);
        } else {
            binding.bottomNavBar.setSelectedItemId(targetItemId);
        }
    }

    // Mo danh sach sinh vien trong Hub Cu tru
    public void openStudents() {
        if (isStaffRole) {
            currentItemId = R.id.nav_booking;
            MenuItem item = binding.bottomNavBar.getMenu().findItem(R.id.nav_booking);
            if (item != null) {
                item.setChecked(true);
            }
        }
        showFragment(TAG_RESIDENCE_HUB, ResidenceHubFragment.class);
        getSupportFragmentManager().executePendingTransactions();
        Fragment frag = getSupportFragmentManager().findFragmentByTag(TAG_RESIDENCE_HUB);
        if (frag instanceof ResidenceHubFragment) {
            ((ResidenceHubFragment) frag).selectChildTab(ResidenceHubFragment.TAB_STUDENTS);
        }
    }

    // Mo danh sach phong KTX (Staff mo Hub tab Phong, Student mo danh sach Phong Firestore)
    public void openRooms() {
        if (isStaffRole) {
            currentItemId = R.id.nav_booking;
            MenuItem item = binding.bottomNavBar.getMenu().findItem(R.id.nav_booking);
            if (item != null) {
                item.setChecked(true);
            }
            showFragment(TAG_RESIDENCE_HUB, ResidenceHubFragment.class);
            getSupportFragmentManager().executePendingTransactions();
            Fragment frag = getSupportFragmentManager().findFragmentByTag(TAG_RESIDENCE_HUB);
            if (frag instanceof ResidenceHubFragment) {
                ((ResidenceHubFragment) frag).selectChildTab(ResidenceHubFragment.TAB_ROOMS);
            }
        } else {
            showFragment(TAG_ROOM_LIST, RoomListFragment.class);
        }
    }

    // Mo tab duyet phuong tien trong Hub Cu tru (Admin / Staff)
    public void openVehicles() {
        if (isStaffRole) {
            currentItemId = R.id.nav_booking;
            MenuItem item = binding.bottomNavBar.getMenu().findItem(R.id.nav_booking);
            if (item != null) {
                item.setChecked(true);
            }
            showFragment(TAG_RESIDENCE_HUB, ResidenceHubFragment.class);
            getSupportFragmentManager().executePendingTransactions();
            Fragment frag = getSupportFragmentManager().findFragmentByTag(TAG_RESIDENCE_HUB);
            if (frag instanceof ResidenceHubFragment) {
                ((ResidenceHubFragment) frag).selectChildTab(ResidenceHubFragment.TAB_VEHICLES);
            }
        }
    }

    // Mo man ban do dat phong KTX (giu nguyen ban do ngay ca khi SV da co phong)
    public void openDormMap() {
        viewingDormMapExplicitly = true;
        currentItemId = R.id.nav_booking;
        showFragment(TAG_BOOKING, BookingFragment.class);
    }

    // Mo phan he Tien ich (san the thao, phong khach)
    public void openUtility() {
        viewingDormMapExplicitly = false;
        int utilityNavId = isStaffRole ? R.id.nav_schedule : R.id.nav_facility;
        currentItemId = utilityNavId;
        MenuItem item = binding.bottomNavBar.getMenu().findItem(utilityNavId);
        if (item != null) {
            item.setChecked(true);
        }
        showFragment(TAG_UTILITY_HUB, UtilityHubFragment.class);
    }

    // Mo phan he Tai chinh tai tab Hoa don hoac Khoan phat
    public void openFinance(int childTab) {
        viewingDormMapExplicitly = false;
        currentItemId = R.id.nav_finance;
        binding.bottomNavBar.getMenu().findItem(R.id.nav_finance).setChecked(true);
        showFragment(TAG_FINANCE_HUB, FinanceHubFragment.class);
        getSupportFragmentManager().executePendingTransactions();
        Fragment frag = getSupportFragmentManager().findFragmentByTag(TAG_FINANCE_HUB);
        if (frag instanceof FinanceHubFragment) {
            ((FinanceHubFragment) frag).selectChildTab(childTab);
        }
    }

    // Mo danh sach khieu nai / yeu cau sua chua
    public void openComplaints() {
        showFragment(TAG_COMPLAINTS, ComplaintListFragment.class);
    }

    // Mo danh ba nhan su & HMC
    public void openStaffDirectory() {
        showFragment(TAG_STAFF, StaffDirectoryFragment.class);
    }

    private int getHomeItemId() {
        if (isMaintenanceRole) {
            return R.id.nav_schedule;
        }
        return isStaffRole ? R.id.nav_management : R.id.nav_booking;
    }

    private boolean handleNavSelection(@IdRes int itemId) {
        viewingDormMapExplicitly = false;
        if (itemId == R.id.nav_management) {
            showFragment(TAG_MANAGEMENT, ManagementFragment.class);
            currentItemId = itemId;
            return true;
        }
        if (itemId == R.id.nav_booking) {
            if (isStaffRole) {
                showFragment(TAG_RESIDENCE_HUB, ResidenceHubFragment.class);
            } else if (studentHasRoom) {
                showFragment(TAG_STUDENT_DASHBOARD, StudentDashboardFragment.class);
            } else {
                showFragment(TAG_BOOKING, BookingFragment.class);
            }
            currentItemId = itemId;
            return true;
        }
        if (itemId == R.id.nav_finance) {
            showFragment(TAG_FINANCE_HUB, FinanceHubFragment.class);
            currentItemId = itemId;
            return true;
        }
        if (itemId == R.id.nav_facility || itemId == R.id.nav_schedule) {
            showFragment(TAG_UTILITY_HUB, UtilityHubFragment.class);
            currentItemId = itemId;
            return true;
        }
        if (itemId == R.id.nav_profile) {
            showFragment(TAG_PROFILE, ProfileFragment.class);
            currentItemId = itemId;
            return true;
        }
        return false;
    }

    private void showFragment(String targetTag, Class<? extends Fragment> fragmentClass) {
        FragmentTransaction tx = getSupportFragmentManager().beginTransaction();

        for (Fragment existing : getSupportFragmentManager().getFragments()) {
            if (existing != null && existing.isAdded() && !targetTag.equals(existing.getTag())) {
                tx.hide(existing);
            }
        }

        Fragment target = getSupportFragmentManager().findFragmentByTag(targetTag);
        if (target == null) {
            tx.add(R.id.fragment_container, fragmentClass, null, targetTag);
        } else {
            tx.show(target);
        }
        tx.commit();
    }

    private boolean isStaff(String role) {
        return Constants.ROLE_ADMIN.equals(role)
                || Constants.ROLE_SUPERVISOR.equals(role)
                || Constants.ROLE_WARDEN.equals(role)
                || Constants.ROLE_MAINTENANCE.equals(role);
    }

    public void signOutAndGoToLogin() {
        authViewModel.logout();
    }

    private void navigateToLoginClearingBackStack() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
