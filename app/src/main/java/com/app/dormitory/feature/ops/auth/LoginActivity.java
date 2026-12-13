package com.app.dormitory.feature.ops.auth;

import android.content.Intent;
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
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.MainActivity;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.databinding.OpsActivityLoginBinding;
import com.google.android.material.textfield.TextInputEditText;

public class LoginActivity extends AppCompatActivity {

    private OpsActivityLoginBinding binding;
    private AuthViewModel authViewModel;
    private boolean isLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);

        if (authViewModel.hasActiveSession()) {
            openMainActivity();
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
    }

    private void setupListeners() {
        binding.btnAuthSubmit.setOnClickListener(v -> {
            if (!isLoading) {
                handleLogin();
            }
        });

        binding.tvForgotPassword.setOnClickListener(v -> {
            if (!isLoading) {
                showForgotPasswordDialog();
            }
        });

        binding.etPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE && !isLoading) {
                handleLogin();
                return true;
            }
            return false;
        });
    }

    private void observeViewModel() {
        authViewModel.getLoginState().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                setLoading(true);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                setLoading(false);
                Toast.makeText(this, "Đăng nhập thành công", Toast.LENGTH_SHORT).show();
                openMainActivity();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                setLoading(false);
                showAuthError(mapErrorMessage(resource.getMessage()));
            }
        });

        authViewModel.getResetPasswordState().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.SUCCESS && resource.getData() != null) {
                Toast.makeText(this, resource.getData(), Toast.LENGTH_LONG).show();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                Toast.makeText(this, mapErrorMessage(resource.getMessage()), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void handleLogin() {
        clearErrors();

        String email = getTextTrimmed(binding.etEmail);
        String password = getRawText(binding.etPassword);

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

        authViewModel.login(email, password);
    }

    private void showForgotPasswordDialog() {
        EditText input = new EditText(this);
        input.setHint("Nhập email đã được cấp");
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

    private void openMainActivity() {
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
        binding.tilEmail.setError(null);
        binding.tilPassword.setError(null);
        binding.tvAuthError.setVisibility(View.GONE);
    }

    private void showAuthError(String message) {
        binding.tvAuthError.setText(message);
        binding.tvAuthError.setVisibility(View.VISIBLE);
    }

    private String mapErrorMessage(String errorCode) {
        if (errorCode == null) {
            return "Đăng nhập thất bại. Vui lòng thử lại.";
        }
        switch (errorCode) {
            case Constants.ERR_INVALID_CREDENTIALS:
                return "Sai email hoặc mật khẩu.";
            case Constants.ERR_USER_DISABLED:
                return "Tài khoản đã bị khóa trên hệ thống.";
            case Constants.ERR_PROFILE_NOT_CONFIGURED:
                return "Tài khoản chưa được cấu hình hồ sơ (thiếu dữ liệu phân quyền). Vui lòng liên hệ Ban quản lý KTX.";
            case Constants.ERR_NETWORK:
                return "Không có kết nối mạng. Vui lòng kiểm tra Internet.";
            case Constants.ERR_INVALID_INPUT:
                return "Vui lòng nhập email hợp lệ và mật khẩu tối thiểu 6 ký tự.";
            default:
                return errorCode;
        }
    }

    private String getTextTrimmed(TextInputEditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString().trim();
    }

    private String getRawText(TextInputEditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString();
    }
}
