package com.app.dormitory.feature.ops.ui;

import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.OpsActivityCreateComplaintBinding;
import com.app.dormitory.feature.ops.viewmodel.OpsViewModel;
import com.app.dormitory.model.Complaint;
import com.bumptech.glide.Glide;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CreateComplaintActivity extends AppCompatActivity {

    private static final String[] TYPE_CODES = {
            Constants.COMPLAINT_TYPE_ELECTRICAL,
            Constants.COMPLAINT_TYPE_PLUMBING,
            Constants.COMPLAINT_TYPE_FURNITURE,
            Constants.COMPLAINT_TYPE_CLEANING,
            Constants.COMPLAINT_TYPE_WIFI,
            Constants.COMPLAINT_TYPE_OTHER
    };

    private static final String[] TYPE_LABELS = {
            "Điện (ELECTRICAL)",
            "Nước (PLUMBING)",
            "Nội thất (FURNITURE)",
            "Vệ sinh (CLEANING)",
            "Mạng / Wifi (WIFI)",
            "Khác (OTHER)"
    };

    private OpsActivityCreateComplaintBinding binding;
    private OpsViewModel opsViewModel;
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private String selectedType = "";
    private Uri selectedImageUri = null;
    private boolean isLoading = false;

    private final ActivityResultLauncher<PickVisualMediaRequest> pickImageLauncher =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) {
                    selectedImageUri = uri;
                    binding.evidencePreviewContainer.setVisibility(View.VISIBLE);
                    Glide.with(this).load(uri).centerCrop().into(binding.ivEvidencePreview);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = OpsActivityCreateComplaintBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.createComplaintRoot, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        opsViewModel = new ViewModelProvider(this).get(OpsViewModel.class);

        binding.btnBackCreateComplaint.setOnClickListener(v -> finish());
        binding.etComplaintType.setOnClickListener(v -> showTypePicker());
        binding.tilComplaintType.setEndIconOnClickListener(v -> showTypePicker());

        binding.btnPickEvidence.setOnClickListener(v -> {
            if (!isLoading) {
                pickImageLauncher.launch(new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build());
            }
        });

        binding.btnRemoveEvidence.setOnClickListener(v -> {
            selectedImageUri = null;
            binding.evidencePreviewContainer.setVisibility(View.GONE);
        });

        binding.btnSubmitComplaint.setOnClickListener(v -> {
            if (!isLoading) {
                handleSubmit();
            }
        });

        observeSubmitEvent();
    }

    private void showTypePicker() {
        new AlertDialog.Builder(this)
                .setTitle("Chọn loại sự cố")
                .setItems(TYPE_LABELS, (dialog, which) -> {
                    selectedType = TYPE_CODES[which];
                    binding.etComplaintType.setText(TYPE_LABELS[which]);
                    binding.tilComplaintType.setError(null);
                })
                .show();
    }

    private void handleSubmit() {
        binding.tilComplaintType.setError(null);
        binding.tilComplaintDesc.setError(null);
        binding.tvComplaintError.setVisibility(View.GONE);

        String desc = binding.etComplaintDesc.getText() == null
                ? ""
                : binding.etComplaintDesc.getText().toString().trim();

        if (TextUtils.isEmpty(selectedType)) {
            binding.tilComplaintType.setError("Vui lòng chọn loại sự cố");
            return;
        }
        if (desc.length() < 10) {
            binding.tilComplaintDesc.setError("Mô tả sự cố cần tối thiểu 10 ký tự");
            binding.etComplaintDesc.requestFocus();
            return;
        }

        Complaint complaint = new Complaint();
        complaint.setStudentId(SessionManager.getInstance().getUid());
        complaint.setType(selectedType);
        complaint.setDescription(desc);

        if (selectedImageUri != null) {
            setLoading(true);
            Uri uriToRead = selectedImageUri;
            ioExecutor.execute(() -> {
                try {
                    byte[] bytes = readUriBytes(uriToRead);
                    mainHandler.post(() -> opsViewModel.raiseComplaint(complaint, bytes));
                } catch (IOException ex) {
                    mainHandler.post(() -> {
                        setLoading(false);
                        showError("Không thể đọc ảnh đã chọn. Vui lòng thử lại.");
                    });
                }
            });
        } else {
            opsViewModel.raiseComplaint(complaint, null);
        }
    }

    private void observeSubmitEvent() {
        opsViewModel.getRaiseComplaintEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                setLoading(true);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                setLoading(false);
                Toast.makeText(this, "Đã gửi yêu cầu sửa chữa thành công", Toast.LENGTH_SHORT).show();
                finish();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                setLoading(false);
                showError(mapError(resource.getMessage()));
            }
        });
    }

    private byte[] readUriBytes(Uri uri) throws IOException {
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) {
                throw new IOException("Cannot open URI");
            }
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int read;
            while ((read = input.read(chunk)) != -1) {
                buffer.write(chunk, 0, read);
            }
            return buffer.toByteArray();
        }
    }

    private void setLoading(boolean loading) {
        isLoading = loading;
        binding.btnSubmitComplaint.setEnabled(!loading);
        binding.tvSubmitComplaint.setVisibility(loading ? View.INVISIBLE : View.VISIBLE);
        binding.pbSubmitComplaint.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void showError(String message) {
        binding.tvComplaintError.setText(message);
        binding.tvComplaintError.setVisibility(View.VISIBLE);
    }

    private String mapError(String code) {
        if (Constants.ERR_VALIDATION.equals(code)) {
            return "Mô tả cần ít nhất 10 ký tự và phải chọn loại sự cố.";
        }
        if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
            return "Chỉ sinh viên mới có quyền gửi phiếu báo hỏng.";
        }
        return code != null ? code : "Gửi yêu cầu thất bại. Vui lòng thử lại.";
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        ioExecutor.shutdownNow();
    }
}
