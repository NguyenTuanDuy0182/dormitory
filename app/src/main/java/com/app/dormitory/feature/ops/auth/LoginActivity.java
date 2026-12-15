package com.app.dormitory.feature.ops.auth;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.Patterns;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.PopupMenu;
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
import com.app.dormitory.databinding.OpsActivityLoginBinding;
import com.google.android.material.textfield.TextInputEditText;

import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

public class LoginActivity extends AppCompatActivity {

    private static final String CCCD_REGEX = "^\\d{12}$";
    private static final DateTimeFormatter DOB_FORMATTER =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);
    private static final String[] ACADEMIC_YEARS = {
            "2021 - 2025",
            "2022 - 2026",
            "2023 - 2027",
            "2024 - 2028",
            "2025 - 2029",
            "2026 - 2030",
            "2027 - 2031"
    };
    private static final String[] SCHOOLS = {
            "ĐH Bách Khoa TP.HCM",
            "ĐH Công nghệ Kỹ thuật TP.HCM",
            "ĐH Khoa học Tự nhiên TP.HCM",
            "ĐH Công nghệ Thông tin TP.HCM",
            "ĐH Khoa học Xã hội và Nhân văn TP.HCM",
            "ĐH Quốc tế TP.HCM",
            "ĐH Kinh tế - Luật TP.HCM",
            "ĐH Khoa học Sức khỏe TP.HCM",
            "ĐH Nông Lâm TP.HCM",
            "ĐH Sư phạm Kỹ thuật TP.HCM"
    };

    private OpsActivityLoginBinding binding;
    private AuthViewModel authViewModel;
    private boolean isRegisterMode = false;
    private boolean isLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);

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

        binding.etRegGender.setOnClickListener(this::showGenderMenu);
        binding.tilRegGender.setEndIconOnClickListener(this::showGenderMenu);
        binding.etRegAcademicYear.setOnClickListener(v -> showAcademicYearPicker());
        binding.tilRegAcademicYear.setEndIconOnClickListener(v -> showAcademicYearPicker());
        binding.etRegSchool.setOnClickListener(v -> showSchoolPicker());
        binding.tilRegSchool.setEndIconOnClickListener(v -> showSchoolPicker());
        setupDobValidation();

        binding.btnAuthSubmit.setOnClickListener(v -> {
            if (!isLoading) {
                if (isRegisterMode) {
                    handleRegister();
                } else {
                    handleLogin();
                }
            }
        });

        binding.tvForgotPassword.setOnClickListener(v -> {
            if (!isLoading) {
                showForgotPasswordDialog();
            }
        });

        binding.etLoginPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE && !isLoading) {
                handleLogin();
                return true;
            }
            return false;
        });

        binding.etRegConfirmPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE && !isLoading) {
                handleRegister();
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

        authViewModel.getRegisterState().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                setLoading(true);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                setLoading(false);
                Toast.makeText(this, "Đăng ký tài khoản thành công", Toast.LENGTH_SHORT).show();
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

            binding.loginFieldsContainer.setVisibility(View.GONE);
            binding.registerFieldsContainer.setVisibility(View.VISIBLE);
            binding.tvAuthSubmit.setText(R.string.auth_btn_register);
        } else {
            binding.tabModeLogin.setBackgroundResource(R.drawable.bg_segment_active);
            binding.tabModeLogin.setTextColor(activeColor);
            binding.tabModeLogin.setTypeface(null, Typeface.BOLD);

            binding.tabModeRegister.setBackground(null);
            binding.tabModeRegister.setTextColor(inactiveColor);
            binding.tabModeRegister.setTypeface(null, Typeface.NORMAL);

            binding.registerFieldsContainer.setVisibility(View.GONE);
            binding.loginFieldsContainer.setVisibility(View.VISIBLE);
            binding.tvAuthSubmit.setText(R.string.auth_btn_login);
        }
    }

    private void handleLogin() {
        clearErrors();

        String identifier = getTextTrimmed(binding.etLoginIdentifier);
        String password = getRawText(binding.etLoginPassword);

        if (TextUtils.isEmpty(identifier)) {
            binding.tilLoginIdentifier.setError("Vui lòng nhập số CCCD");
            binding.etLoginIdentifier.requestFocus();
            return;
        }
        if (TextUtils.isEmpty(password)) {
            binding.tilLoginPassword.setError("Vui lòng nhập mật khẩu");
            binding.etLoginPassword.requestFocus();
            return;
        }

        // Delegate to AuthViewModel so passwords < 6 chars still return INVALID_CREDENTIALS
        authViewModel.login(identifier, password);
    }

    private void handleRegister() {
        clearErrors();

        String cccd = getTextTrimmed(binding.etRegCccd);
        String name = getTextTrimmed(binding.etRegName);
        String mssv = getTextTrimmed(binding.etRegMssv);
        String gender = getTextTrimmed(binding.etRegGender);
        String dob = getTextTrimmed(binding.etRegDob);
        String academicYear = getTextTrimmed(binding.etRegAcademicYear);
        String school = getTextTrimmed(binding.etRegSchool);
        String major = getTextTrimmed(binding.etRegMajor);
        String phone = getTextTrimmed(binding.etRegPhone);
        String address = getTextTrimmed(binding.etRegAddress);
        String email = getTextTrimmed(binding.etRegEmail);
        String password = getRawText(binding.etRegPassword);
        String confirmPassword = getRawText(binding.etRegConfirmPassword);

        if (!cccd.matches(CCCD_REGEX)) {
            binding.tilRegCccd.setError("Số CCCD phải gồm đúng 12 chữ số");
            binding.etRegCccd.requestFocus();
            return;
        }
        if (TextUtils.isEmpty(name)) {
            binding.tilRegName.setError("Vui lòng nhập họ và tên");
            binding.etRegName.requestFocus();
            return;
        }
        if (TextUtils.isEmpty(mssv)) {
            binding.tilRegMssv.setError("Vui lòng nhập MSSV");
            binding.etRegMssv.requestFocus();
            return;
        }
        String dobError = validateDobError(dob);
        if (dobError != null) {
            binding.tilRegDob.setError(dobError);
            binding.etRegDob.requestFocus();
            return;
        }
        if (TextUtils.isEmpty(academicYear)) {
            binding.tilRegAcademicYear.setError("Vui lòng chọn khóa học");
            return;
        }
        if (TextUtils.isEmpty(school)) {
            binding.tilRegSchool.setError("Vui lòng chọn tên trường");
            return;
        }
        if (TextUtils.isEmpty(major)) {
            binding.tilRegMajor.setError("Vui lòng nhập khoa / ngành");
            binding.etRegMajor.requestFocus();
            return;
        }
        if (TextUtils.isEmpty(phone)) {
            binding.tilRegPhone.setError("Vui lòng nhập số điện thoại");
            binding.etRegPhone.requestFocus();
            return;
        }
        if (TextUtils.isEmpty(address)) {
            binding.tilRegAddress.setError("Vui lòng nhập địa chỉ trên CCCD");
            binding.etRegAddress.requestFocus();
            return;
        }
        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.tilRegEmail.setError("Vui lòng nhập email hợp lệ");
            binding.etRegEmail.requestFocus();
            return;
        }
        if (password.length() < 6) {
            binding.tilRegPassword.setError("Mật khẩu phải có ít nhất 6 ký tự");
            binding.etRegPassword.requestFocus();
            return;
        }
        if (!password.equals(confirmPassword)) {
            binding.tilRegConfirmPassword.setError("Mật khẩu xác nhận không khớp");
            binding.etRegConfirmPassword.requestFocus();
            return;
        }

        RegisterRequest request = new RegisterRequest(
                cccd, name, mssv, dob, gender, school, major, academicYear, phone, address, email, password
        );
        authViewModel.register(request);
    }

    private void showGenderMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, 0, 0, "Nam");
        popup.getMenu().add(0, 1, 1, "Nữ");
        popup.setOnMenuItemClickListener(item -> {
            binding.etRegGender.setText(item.getTitle());
            return true;
        });
        popup.show();
    }

    private void showAcademicYearPicker() {
        new AlertDialog.Builder(this)
                .setTitle("Chọn khóa học")
                .setItems(ACADEMIC_YEARS, (dialog, which) -> {
                    binding.etRegAcademicYear.setText(ACADEMIC_YEARS[which]);
                    binding.tilRegAcademicYear.setError(null);
                })
                .show();
    }

    private void showSchoolPicker() {
        new AlertDialog.Builder(this)
                .setTitle("Chọn trường đại học")
                .setItems(SCHOOLS, (dialog, which) -> {
                    binding.etRegSchool.setText(SCHOOLS[which]);
                    binding.tilRegSchool.setError(null);
                })
                .show();
    }

    private void setupDobValidation() {
        binding.etRegDob.addTextChangedListener(new TextWatcher() {
            private boolean isFormatting = false;

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (isFormatting) {
                    return;
                }
                isFormatting = true;

                String digits = s.toString().replaceAll("\\D", "");
                if (digits.length() > 8) {
                    digits = digits.substring(0, 8);
                }

                StringBuilder formatted = new StringBuilder();
                for (int i = 0; i < digits.length(); i++) {
                    if (i == 2 || i == 4) {
                        formatted.append('/');
                    }
                    formatted.append(digits.charAt(i));
                }

                String result = formatted.toString();
                if (!result.equals(s.toString())) {
                    s.replace(0, s.length(), result);
                }

                if (result.length() == 10) {
                    binding.tilRegDob.setError(validateDobError(result));
                } else {
                    binding.tilRegDob.setError(null);
                }

                isFormatting = false;
            }
        });

        binding.etRegDob.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                String currentDob = getTextTrimmed(binding.etRegDob);
                if (!TextUtils.isEmpty(currentDob)) {
                    binding.tilRegDob.setError(validateDobError(currentDob));
                }
            }
        });
    }

    private String validateDobError(String dob) {
        if (TextUtils.isEmpty(dob)) {
            return "Vui lòng nhập ngày sinh";
        }
        if (!dob.matches("^\\d{2}/\\d{2}/\\d{4}$")) {
            return "Nhập đủ ngày sinh dd/MM/yyyy";
        }
        try {
            LocalDate parsed = LocalDate.parse(dob, DOB_FORMATTER);
            LocalDate today = LocalDate.now();
            if (parsed.isAfter(today)) {
                return "Ngày sinh không được lớn hơn hôm nay";
            }
            int age = Period.between(parsed, today).getYears();
            if (age < 16) {
                return "Sinh viên phải từ 16 tuổi trở lên";
            }
            if (age > 40) {
                return "Tuổi sinh viên không hợp lệ (16 - 40 tuổi)";
            }
            return null;
        } catch (DateTimeParseException ex) {
            return "Ngày sinh không tồn tại trên lịch";
        }
    }

    private void showForgotPasswordDialog() {
        EditText input = new EditText(this);
        input.setHint("Nhập số CCCD (12 số) hoặc Email");
        input.setInputType(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        String currentIdentifier = getTextTrimmed(binding.etLoginIdentifier);
        if (!TextUtils.isEmpty(currentIdentifier)) {
            input.setText(currentIdentifier);
            input.setSelection(currentIdentifier.length());
        }

        int padH = Math.round(20 * getResources().getDisplayMetrics().density);
        int padV = Math.round(12 * getResources().getDisplayMetrics().density);
        FrameLayout wrapper = new FrameLayout(this);
        wrapper.setPadding(padH, padV, padH, 0);
        wrapper.addView(input);

        new AlertDialog.Builder(this)
                .setTitle("Đặt lại mật khẩu")
                .setMessage("Firebase sẽ gửi liên kết đặt lại mật khẩu về email đã đăng ký.")
                .setView(wrapper)
                .setPositiveButton("Gửi email", (dialog, which) -> {
                    String resetId = input.getText().toString().trim();
                    if (TextUtils.isEmpty(resetId)) {
                        Toast.makeText(this, "Vui lòng nhập số CCCD hoặc email", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    authViewModel.sendPasswordReset(resetId);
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
        binding.tilLoginIdentifier.setError(null);
        binding.tilLoginPassword.setError(null);
        binding.tilRegCccd.setError(null);
        binding.tilRegName.setError(null);
        binding.tilRegMssv.setError(null);
        binding.tilRegDob.setError(null);
        binding.tilRegAcademicYear.setError(null);
        binding.tilRegSchool.setError(null);
        binding.tilRegMajor.setError(null);
        binding.tilRegPhone.setError(null);
        binding.tilRegAddress.setError(null);
        binding.tilRegEmail.setError(null);
        binding.tilRegPassword.setError(null);
        binding.tilRegConfirmPassword.setError(null);
        binding.tvAuthError.setVisibility(View.GONE);
    }

    private void showAuthError(String message) {
        binding.tvAuthError.setText(message);
        binding.tvAuthError.setVisibility(View.VISIBLE);
    }

    private String mapErrorMessage(String errorCode) {
        if (errorCode == null) {
            return "Xác thực thất bại. Vui lòng thử lại.";
        }
        switch (errorCode) {
            case Constants.ERR_INVALID_CREDENTIALS:
                return "Sai số CCCD hoặc mật khẩu.";
            case Constants.ERR_USER_DISABLED:
                return "Tài khoản đã bị khóa trên hệ thống.";
            case Constants.ERR_PROFILE_NOT_CONFIGURED:
                return "Tài khoản chưa được cấu hình hồ sơ. Vui lòng liên hệ Ban quản lý KTX.";
            case Constants.ERR_CCCD_ALREADY_IN_USE:
                return "Số CCCD này đã được đăng ký tài khoản.";
            case Constants.ERR_EMAIL_ALREADY_IN_USE:
                return "Email này đã được sử dụng cho tài khoản khác.";
            case Constants.ERR_WEAK_PASSWORD:
                return "Mật khẩu quá yếu (cần ít nhất 6 ký tự).";
            case Constants.ERR_NETWORK:
                return "Không có kết nối mạng. Vui lòng kiểm tra Internet.";
            case Constants.ERR_INVALID_INPUT:
                return "Vui lòng kiểm tra lại thông tin đã nhập.";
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
