package com.app.dormitory.feature.ops.auth;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.MainActivity;
import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.OpsActivityLoginBinding;
import com.google.android.material.textfield.TextInputEditText;

public class LoginActivity extends AppCompatActivity {

    private OpsActivityLoginBinding binding;
    private AuthViewModel authViewModel;
    private SessionManager sessionManager;

    private boolean isRegisterMode = false;
    private boolean isLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        sessionManager = new SessionManager(this);

        if (authViewModel.isLoggedIn()) {
            syncSessionAndOpenMain();
            return;
        }

        WindowCompat.enableEdgeToEdge(getWindow());
        binding = OpsActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.loginRoot, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        setupListeners();
        observeViewModel();
        applyAuthMode(false);
    }

    private void setupListeners() {
        binding.tabModeLogin.setOnClickListener(v -> {
            if (!isLoading) {
                applyAuthMode(false);
            }
        });
        binding.tabModeRegister.setOnClickListener(v -> {
            if (!isLoading) {
                applyAuthMode(true);
            }
        });

        binding.btnAuthSubmit.setOnClickListener(v -> {
            if (!isLoading) {
                handleSubmit();
            }
        });

        binding.tvForgotPassword.setOnClickListener(v -> {
            if (!isLoading) {
                showForgotPasswordDialog();
            }
        });

        binding.etPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (!isRegisterMode && actionId == EditorInfo.IME_ACTION_DONE && !isLoading) {
                handleSubmit();
                return true;
            }
            return false;
        });

        binding.etConfirmPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (isRegisterMode && actionId == EditorInfo.IME_ACTION_DONE && !isLoading) {
                handleSubmit();
                return true;
            }
            return false;
        });
    }

    private void observeViewModel() {
        authViewModel.getAuthState().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                setLoading(true);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                setLoading(false);
                String msg = resource.getData() != null ? resource.getData() : "Đăng nhập thành công";
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                syncSessionAndOpenMain();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                setLoading(false);
                if (resource.getMessage() != null) {
                    showAuthError(resource.getMessage());
                }
            }
        });

        authViewModel.getResetPasswordState().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.SUCCESS && resource.getData() != null) {
                Toast.makeText(this, resource.getData(), Toast.LENGTH_LONG).show();
            } else if (resource.getStatus() == Resource.Status.ERROR && resource.getMessage() != null) {
                Toast.makeText(this, resource.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void applyAuthMode(boolean register) {
        isRegisterMode = register;
        clearErrors();

        int activeColor = ContextCompat.getColor(this, R.color.primary_blue);
        int inactiveColor = ContextCompat.getColor(this, R.color.text_muted);

        if (register) {
            binding.tabModeRegister.setBackgroundResource(R.drawable.bg_segment_active);
            binding.tabModeRegister.setTextColor(activeColor);
            binding.tabModeRegister.setTypeface(null, Typeface.BOLD);

            binding.tabModeLogin.setBackground(null);
            binding.tabModeLogin.setTextColor(inactiveColor);
            binding.tabModeLogin.setTypeface(null, Typeface.NORMAL);

            binding.tilFullName.setVisibility(View.VISIBLE);
            binding.tilConfirmPassword.setVisibility(View.VISIBLE);
            binding.tvForgotPassword.setVisibility(View.GONE);
            binding.etPassword.setImeOptions(EditorInfo.IME_ACTION_NEXT);
            binding.tvAuthSubmit.setText(R.string.auth_btn_register);
        } else {
            binding.tabModeLogin.setBackgroundResource(R.drawable.bg_segment_active);
            binding.tabModeLogin.setTextColor(activeColor);
            binding.tabModeLogin.setTypeface(null, Typeface.BOLD);

            binding.tabModeRegister.setBackground(null);
            binding.tabModeRegister.setTextColor(inactiveColor);
            binding.tabModeRegister.setTypeface(null, Typeface.NORMAL);

            binding.tilFullName.setVisibility(View.GONE);
            binding.tilConfirmPassword.setVisibility(View.GONE);
            binding.tvForgotPassword.setVisibility(View.VISIBLE);
            binding.etPassword.setImeOptions(EditorInfo.IME_ACTION_DONE);
            binding.tvAuthSubmit.setText(R.string.auth_btn_login);
        }
    }

    private void handleSubmit() {
        clearErrors();

        String fullName = getTextTrimmed(binding.etFullName);
        String email = getTextTrimmed(binding.etEmail);
        String password = getRawText(binding.etPassword);
        String confirmPassword = getRawText(binding.etConfirmPassword);

        if (isRegisterMode && TextUtils.isEmpty(fullName)) {
            binding.tilFullName.setError("Vui lòng nhập họ và tên");
            binding.etFullName.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.tilEmail.setError("Vui lòng nhập email hợp lệ");
            binding.etEmail.requestFocus();
            return;
        }

        if (password.length() < 6) {
            binding.tilPassword.setError("Mật khẩu phải có ít nhất 6 ký tự");
            binding.etPassword.requestFocus();
            return;
        }

        if (isRegisterMode && !password.equals(confirmPassword)) {
            binding.tilConfirmPassword.setError("Mật khẩu xác nhận không khớp");
            binding.etConfirmPassword.requestFocus();
            return;
        }

        if (isRegisterMode) {
            authViewModel.register(fullName, email, password);
        } else {
            authViewModel.login(email, password);
        }
    }

    private void showForgotPasswordDialog() {
        EditText input = new EditText(this);
        input.setHint("Nhập email đã đăng ký");
        input.setInputType(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        String currentEmail = getTextTrimmed(binding.etEmail);
        if (!TextUtils.isEmpty(currentEmail)) {
            input.setText(currentEmail);
            input.setSelection(currentEmail.length());
        }

        int padH = Math.round(20 * getResources().getDisplayMetrics().density);
        int padV = Math.round(12 * getResources().getDisplayMetrics().density);
        FrameLayout wrapper = new FrameLayout(this);
        wrapper.setPadding(padH, padV, padH, 0);
        wrapper.addView(input);

        new AlertDialog.Builder(this)
                .setTitle("Đặt lại mật khẩu")
                .setMessage("Firebase sẽ gửi liên kết đặt lại mật khẩu về email của bạn.")
                .setView(wrapper)
                .setPositiveButton("Gửi email", (dialog, which) -> {
                    String resetEmail = input.getText().toString().trim();
                    if (TextUtils.isEmpty(resetEmail) || !Patterns.EMAIL_ADDRESS.matcher(resetEmail).matches()) {
                        Toast.makeText(this, "Vui lòng nhập email hợp lệ", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    authViewModel.sendPasswordReset(resetEmail);
                })
                .setNegativeButton("Huỷ", null)
                .show();
    }

    private void syncSessionAndOpenMain() {
        sessionManager.saveSession(
                authViewModel.getCurrentUserId(),
                Constants.ROLE_STUDENT,
                null,
                authViewModel.getCurrentDisplayName(),
                authViewModel.getCurrentEmail()
        );
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void setLoading(boolean loading) {
        isLoading = loading;
        binding.btnAuthSubmit.setEnabled(!loading);
        binding.tvAuthSubmit.setVisibility(loading ? View.INVISIBLE : View.VISIBLE);
        binding.progressAuth.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void clearErrors() {
        binding.tilFullName.setError(null);
        binding.tilEmail.setError(null);
        binding.tilPassword.setError(null);
        binding.tilConfirmPassword.setError(null);
        binding.tvAuthError.setVisibility(View.GONE);
    }

    private void showAuthError(String message) {
        binding.tvAuthError.setText(message);
        binding.tvAuthError.setVisibility(View.VISIBLE);
    }

    private String getTextTrimmed(TextInputEditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString().trim();
    }

    private String getRawText(TextInputEditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString();
    }
}
