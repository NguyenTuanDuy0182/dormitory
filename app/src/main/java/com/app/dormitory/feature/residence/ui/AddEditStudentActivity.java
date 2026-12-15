package com.app.dormitory.feature.residence.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.R;
import com.app.dormitory.core.AcademicCohortUtils;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.ResActivityAddEditStudentBinding;
import com.app.dormitory.feature.residence.viewmodel.ResidenceViewModel;
import com.app.dormitory.model.Student;

import java.util.HashMap;
import java.util.Map;

public class AddEditStudentActivity extends AppCompatActivity {

    public static final String EXTRA_STUDENT_ID = "extra_student_id";
    private static final String[] GENDERS = {"Nam", "Nữ"};

    private ResActivityAddEditStudentBinding binding;
    private ResidenceViewModel viewModel;

    @Nullable
    private String editingStudentId;
    private boolean isStudentSelfEdit;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ResActivityAddEditStudentBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootAddEditStudent, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        viewModel = new ViewModelProvider(this).get(ResidenceViewModel.class);
        editingStudentId = getIntent().getStringExtra(EXTRA_STUDENT_ID);
        isStudentSelfEdit = Constants.ROLE_STUDENT.equals(SessionManager.getInstance().getRole());

        if (isStudentSelfEdit && TextUtils.isEmpty(editingStudentId)) {
            editingStudentId = SessionManager.getInstance().getUid();
        }

        binding.btnBackAddEditStudent.setOnClickListener(v -> finish());

        ArrayAdapter<String> genderAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, GENDERS);
        binding.actvStudentGender.setAdapter(genderAdapter);
        binding.actvStudentGender.setText(GENDERS[0], false);

        if (isStudentSelfEdit) {
            binding.tvAddEditStudentTitle.setText(R.string.res_title_edit_profile);
            binding.groupAdminFields.setVisibility(View.GONE);
        } else if (!TextUtils.isEmpty(editingStudentId)) {
            binding.tvAddEditStudentTitle.setText(R.string.res_title_edit_student);
            binding.etStudentId.setEnabled(false);
        } else {
            binding.tvAddEditStudentTitle.setText(R.string.res_title_add_student);
        }

        setupCohortAutoSync();
        binding.btnSaveStudent.setOnClickListener(v -> submit());

        observeViewModel();

        if (!TextUtils.isEmpty(editingStudentId)) {
            viewModel.loadStudentDetail(editingStudentId);
        }
    }

    // Tu dong dong bo nam hoc so (1..6) khi nhap nam vao va nam ket thuc khoa
    private void setupCohortAutoSync() {
        TextWatcher cohortWatcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                int entry = parseIntOrZero(textOf(binding.etEntryYear));
                int grad = parseIntOrZero(textOf(binding.etGraduationYear));
                if (AcademicCohortUtils.isValidCohort(entry, grad)) {
                    int studyYear = AcademicCohortUtils.computeStudyYear(entry, grad);
                    binding.etStudyYear.setText(String.valueOf(studyYear));
                }
            }
        };
        binding.etEntryYear.addTextChangedListener(cohortWatcher);
        binding.etGraduationYear.addTextChangedListener(cohortWatcher);
    }

    private void observeViewModel() {
        viewModel.getStudentDetailState().observe(this, resource -> {
            if (resource != null && resource.getStatus() == Resource.Status.SUCCESS
                    && resource.getData() != null) {
                populateExisting(resource.getData().getStudent());
            }
        });

        viewModel.getSaveStudentEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            handleSubmitResource(resource, "Thêm sinh viên thành công");
            if (resource.getStatus() != Resource.Status.LOADING) {
                viewModel.consumeSaveStudentEvent();
            }
        });

        viewModel.getUpdateStudentEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            handleSubmitResource(resource, "Cập nhật hồ sơ thành công");
            if (resource.getStatus() != Resource.Status.LOADING) {
                viewModel.consumeUpdateStudentEvent();
            }
        });
    }

    private void handleSubmitResource(@NonNull Resource<Void> resource, @NonNull String successMsg) {
        if (resource.getStatus() == Resource.Status.LOADING) {
            setLoading(true);
        } else if (resource.getStatus() == Resource.Status.SUCCESS) {
            setLoading(false);
            Toast.makeText(this, successMsg, Toast.LENGTH_SHORT).show();
            finish();
        } else if (resource.getStatus() == Resource.Status.ERROR) {
            setLoading(false);
            Toast.makeText(this, mapError(resource.getMessage()), Toast.LENGTH_LONG).show();
        }
    }

    private void populateExisting(@NonNull Student student) {
        binding.etStudentId.setText(student.getStudentId());
        binding.etStudentName.setText(student.getName());
        if (!TextUtils.isEmpty(student.getGender())) {
            binding.actvStudentGender.setText(student.getGender(), false);
        }
        binding.etStudentProgram.setText(student.getProgram());
        if (student.getEntryYear() > 0) {
            binding.etEntryYear.setText(String.valueOf(student.getEntryYear()));
        }
        if (student.getGraduationYear() > 0) {
            binding.etGraduationYear.setText(String.valueOf(student.getGraduationYear()));
        }
        if (student.getYear() > 0) {
            binding.etStudyYear.setText(String.valueOf(student.getYear()));
        }
        binding.etStudentContact.setText(student.getContact());
        binding.etStudentAddress.setText(student.getAddress());
    }

    private void submit() {
        String contact = textOf(binding.etStudentContact);
        String address = textOf(binding.etStudentAddress);
        if (contact.isEmpty() || address.isEmpty()) {
            Toast.makeText(this, "Vui lòng nhập đầy đủ số điện thoại và địa chỉ.", Toast.LENGTH_SHORT).show();
            return;
        }

        if (isStudentSelfEdit) {
            Map<String, Object> fields = new HashMap<>();
            fields.put("contact", contact);
            fields.put("address", address);
            viewModel.updateStudent(editingStudentId, fields);
            return;
        }

        String studentId = textOf(binding.etStudentId).toUpperCase();
        String name = textOf(binding.etStudentName);
        String gender = binding.actvStudentGender.getText() != null
                ? binding.actvStudentGender.getText().toString().trim() : "";
        String program = textOf(binding.etStudentProgram);
        int entryYear = parseIntOrZero(textOf(binding.etEntryYear));
        int gradYear = parseIntOrZero(textOf(binding.etGraduationYear));
        int studyYear = parseIntOrZero(textOf(binding.etStudyYear));

        if (!AcademicCohortUtils.isValidCohort(entryYear, gradYear)) {
            Toast.makeText(this, "Vui lòng nhập năm nhập học và năm kết thúc hợp lệ (cách nhau 1 - 6 năm).",
                    Toast.LENGTH_LONG).show();
            return;
        }
        if (studyYear < 1 || studyYear > 6) {
            studyYear = AcademicCohortUtils.computeStudyYear(entryYear, gradYear);
        }

        if (!TextUtils.isEmpty(editingStudentId)) {
            Map<String, Object> fields = new HashMap<>();
            fields.put("name", name);
            fields.put("gender", gender);
            fields.put("program", program);
            fields.put("entryYear", entryYear);
            fields.put("graduationYear", gradYear);
            fields.put("academicYear", AcademicCohortUtils.formatRange(entryYear, gradYear));
            fields.put("year", studyYear);
            fields.put("contact", contact);
            fields.put("address", address);
            viewModel.updateStudent(editingStudentId, fields);
            return;
        }

        Student student = new Student();
        student.setStudentId(studentId);
        student.setName(name);
        student.setGender(gender);
        student.setProgram(program);
        student.setEntryYear(entryYear);
        student.setGraduationYear(gradYear);
        student.setAcademicYear(AcademicCohortUtils.formatRange(entryYear, gradYear));
        student.setYear(studyYear);
        student.setContact(contact);
        student.setAddress(address);
        viewModel.createStudent(student);
    }

    private void setLoading(boolean loading) {
        binding.pbSaveStudent.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.btnSaveStudent.setEnabled(!loading);
    }

    @NonNull
    private String textOf(@NonNull android.widget.EditText editText) {
        return editText.getText() != null ? editText.getText().toString().trim() : "";
    }

    private int parseIntOrZero(@NonNull String raw) {
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    @NonNull
    private String mapError(@Nullable String code) {
        if (Constants.ERR_DUPLICATE_STUDENT_ID.equals(code)) {
            return "Mã sinh viên đã tồn tại.";
        }
        if (Constants.ERR_VALIDATION.equals(code)) {
            return "Thông tin chưa hợp lệ (MSSV chỉ gồm chữ in hoa/số/dấu '-', năm học 1-6).";
        }
        if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
            return "Bạn không có quyền thực hiện thao tác này.";
        }
        return code != null ? code : "Không thể lưu thông tin sinh viên.";
    }
}
