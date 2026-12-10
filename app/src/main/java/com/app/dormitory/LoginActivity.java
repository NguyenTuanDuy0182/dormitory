package com.app.dormitory;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;

public class LoginActivity extends AppCompatActivity {

    private FirebaseAuth firebaseAuth;

    private TextView tabLogin;
    private TextView tabRegister;
    private TextView tvAuthError;
    private TextView tvForgotPassword;
    private TextView tvSubmit;
    private ProgressBar progressAuth;
    private FrameLayout btnSubmit;

    private TextInputLayout tilFullName;
    private TextInputLayout tilEmail;
    private TextInputLayout tilPassword;
    private TextInputLayout tilConfirmPassword;

    private TextInputEditText etFullName;
    private TextInputEditText etEmail;
    private TextInputEditText etPassword;
    private TextInputEditText etConfirmPassword;

    private boolean isRegisterMode = false;
    private boolean isLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        firebaseAuth = FirebaseAuth.getInstance();
        if (firebaseAuth.getCurrentUser() != null) {
            openMainActivity();
            return;
        }

        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_login);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.login_root), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        bindViews();
        setupListeners();
        applyAuthMode(false);
    }

    private void bindViews() {
        tabLogin = findViewById(R.id.tab_mode_login);
        tabRegister = findViewById(R.id.tab_mode_register);
        tvAuthError = findViewById(R.id.tv_auth_error);
        tvForgotPassword = findViewById(R.id.tv_forgot_password);
        tvSubmit = findViewById(R.id.tv_auth_submit);
        progressAuth = findViewById(R.id.progress_auth);
        btnSubmit = findViewById(R.id.btn_auth_submit);

        tilFullName = findViewById(R.id.til_full_name);
        tilEmail = findViewById(R.id.til_email);
        tilPassword = findViewById(R.id.til_password);
        tilConfirmPassword = findViewById(R.id.til_confirm_password);

        etFullName = findViewById(R.id.et_full_name);
        etEmail = findViewById(R.id.et_email);
        etPassword = findViewById(R.id.et_password);
        etConfirmPassword = findViewById(R.id.et_confirm_password);
    }

    private void setupListeners() {
        tabLogin.setOnClickListener(v -> {
            if (!isLoading) applyAuthMode(false);
        });
        tabRegister.setOnClickListener(v -> {
            if (!isLoading) applyAuthMode(true);
        });

        btnSubmit.setOnClickListener(v -> {
            if (!isLoading) handleSubmit();
        });

        tvForgotPassword.setOnClickListener(v -> {
            if (!isLoading) showForgotPasswordDialog();
        });

        etPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (!isRegisterMode && actionId == EditorInfo.IME_ACTION_DONE && !isLoading) {
                handleSubmit();
                return true;
            }
            return false;
        });

        etConfirmPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (isRegisterMode && actionId == EditorInfo.IME_ACTION_DONE && !isLoading) {
                handleSubmit();
                return true;
            }
            return false;
        });
    }

    private void applyAuthMode(boolean register) {
        isRegisterMode = register;
        clearErrors();

        int activeColor = ContextCompat.getColor(this, R.color.primary_blue);
        int inactiveColor = ContextCompat.getColor(this, R.color.text_muted);

        if (register) {
            tabRegister.setBackgroundResource(R.drawable.bg_segment_active);
            tabRegister.setTextColor(activeColor);
            tabRegister.setTypeface(null, Typeface.BOLD);

            tabLogin.setBackground(null);
            tabLogin.setTextColor(inactiveColor);
            tabLogin.setTypeface(null, Typeface.NORMAL);

            tilFullName.setVisibility(View.VISIBLE);
            tilConfirmPassword.setVisibility(View.VISIBLE);
            tvForgotPassword.setVisibility(View.GONE);
            etPassword.setImeOptions(EditorInfo.IME_ACTION_NEXT);
            tvSubmit.setText(R.string.auth_btn_register);
        } else {
            tabLogin.setBackgroundResource(R.drawable.bg_segment_active);
            tabLogin.setTextColor(activeColor);
            tabLogin.setTypeface(null, Typeface.BOLD);

            tabRegister.setBackground(null);
            tabRegister.setTextColor(inactiveColor);
            tabRegister.setTypeface(null, Typeface.NORMAL);

            tilFullName.setVisibility(View.GONE);
            tilConfirmPassword.setVisibility(View.GONE);
            tvForgotPassword.setVisibility(View.VISIBLE);
            etPassword.setImeOptions(EditorInfo.IME_ACTION_DONE);
            tvSubmit.setText(R.string.auth_btn_login);
        }
    }

    private void handleSubmit() {
        clearErrors();

        String fullName = getTextTrimmed(etFullName);
        String email = getTextTrimmed(etEmail);
        String password = getRawText(etPassword);
        String confirmPassword = getRawText(etConfirmPassword);

        if (isRegisterMode && TextUtils.isEmpty(fullName)) {
            tilFullName.setError("Vui lòng nhập họ và tên");
            etFullName.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            tilEmail.setError("Vui lòng nhập email hợp lệ");
            etEmail.requestFocus();
            return;
        }

        if (password.length() < 6) {
            tilPassword.setError("Mật khẩu phải có ít nhất 6 ký tự");
            etPassword.requestFocus();
            return;
        }

        if (isRegisterMode && !password.equals(confirmPassword)) {
            tilConfirmPassword.setError("Mật khẩu xác nhận không khớp");
            etConfirmPassword.requestFocus();
            return;
        }

        setLoading(true);
        if (isRegisterMode) {
            performRegister(fullName, email, password);
        } else {
            performLogin(email, password);
        }
    }

    private void performLogin(String email, String password) {
        firebaseAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    setLoading(false);
                    if (task.isSuccessful()) {
                        Toast.makeText(this, "Đăng nhập thành công", Toast.LENGTH_SHORT).show();
                        openMainActivity();
                    } else {
                        showAuthError(mapFirebaseError(task.getException()));
                    }
                });
    }

    private void performRegister(String fullName, String email, String password) {
        firebaseAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser user = firebaseAuth.getCurrentUser();
                        if (user != null) {
                            UserProfileChangeRequest profileUpdates = new UserProfileChangeRequest.Builder()
                                    .setDisplayName(fullName)
                                    .build();
                            user.updateProfile(profileUpdates)
                                    .addOnCompleteListener(updateTask -> {
                                        setLoading(false);
                                        Toast.makeText(this, "Tạo tài khoản thành công", Toast.LENGTH_SHORT).show();
                                        openMainActivity();
                                    });
                        } else {
                            setLoading(false);
                            openMainActivity();
                        }
                    } else {
                        setLoading(false);
                        showAuthError(mapFirebaseError(task.getException()));
                    }
                });
    }

    private void showForgotPasswordDialog() {
        EditText input = new EditText(this);
        input.setHint("Nhập email đã đăng ký");
        input.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        String currentEmail = getTextTrimmed(etEmail);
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
                    firebaseAuth.sendPasswordResetEmail(resetEmail)
                            .addOnSuccessListener(unused ->
                                    Toast.makeText(this, "Đã gửi email đặt lại mật khẩu tới " + resetEmail, Toast.LENGTH_LONG).show())
                            .addOnFailureListener(e ->
                                    Toast.makeText(this, mapFirebaseError(e), Toast.LENGTH_LONG).show());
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
        btnSubmit.setEnabled(!loading);
        tvSubmit.setVisibility(loading ? View.INVISIBLE : View.VISIBLE);
        progressAuth.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void clearErrors() {
        tilFullName.setError(null);
        tilEmail.setError(null);
        tilPassword.setError(null);
        tilConfirmPassword.setError(null);
        tvAuthError.setVisibility(View.GONE);
    }

    private void showAuthError(String message) {
        tvAuthError.setText(message);
        tvAuthError.setVisibility(View.VISIBLE);
    }

    private String mapFirebaseError(Exception exception) {
        if (exception instanceof FirebaseNetworkException) {
            return "Không có kết nối mạng. Vui lòng kiểm tra Internet.";
        }
        if (exception instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) exception).getErrorCode();
            switch (code) {
                case "ERROR_INVALID_CREDENTIAL":
                case "ERROR_WRONG_PASSWORD":
                case "ERROR_USER_NOT_FOUND":
                    return "Email hoặc mật khẩu không chính xác.";
                case "ERROR_EMAIL_ALREADY_IN_USE":
                    return "Email này đã được đăng ký tài khoản.";
                case "ERROR_INVALID_EMAIL":
                    return "Địa chỉ email không hợp lệ.";
                case "ERROR_WEAK_PASSWORD":
                    return "Mật khẩu quá yếu (cần ít nhất 6 ký tự).";
                case "ERROR_USER_DISABLED":
                    return "Tài khoản này đã bị vô hiệu hóa.";
                case "ERROR_TOO_MANY_REQUESTS":
                    return "Thử quá nhiều lần. Vui lòng đợi một lát rồi thử lại.";
                case "ERROR_OPERATION_NOT_ALLOWED":
                    return "Chưa bật phương thức Email/Password trên Firebase Console.";
                default:
                    return exception.getLocalizedMessage() != null
                            ? exception.getLocalizedMessage()
                            : "Xác thực thất bại (" + code + ").";
            }
        }
        return exception != null && exception.getLocalizedMessage() != null
                ? exception.getLocalizedMessage()
                : "Đã xảy ra lỗi xác thực. Vui lòng thử lại.";
    }

    private String getTextTrimmed(TextInputEditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString().trim();
    }

    private String getRawText(TextInputEditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString();
    }
}
