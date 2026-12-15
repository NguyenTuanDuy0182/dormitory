package com.app.dormitory.feature.residence.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.ResFragmentStudentListBinding;
import com.app.dormitory.feature.residence.ui.adapter.StudentAdapter;
import com.app.dormitory.feature.residence.viewmodel.ResidenceViewModel;
import com.app.dormitory.model.Student;

import java.util.Collections;
import java.util.List;

public class StudentListFragment extends Fragment {

    private ResFragmentStudentListBinding binding;
    private ResidenceViewModel viewModel;
    private StudentAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = ResFragmentStudentListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(ResidenceViewModel.class);

        adapter = new StudentAdapter(student -> {
            Intent intent = new Intent(requireContext(), StudentDetailActivity.class);
            intent.putExtra(StudentDetailActivity.EXTRA_STUDENT_ID, student.getEffectiveId());
            startActivity(intent);
        });
        binding.rvStudents.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvStudents.setAdapter(adapter);

        if (Constants.ROLE_ADMIN.equals(SessionManager.getInstance().getRole())) {
            binding.fabAddStudent.setVisibility(View.VISIBLE);
            binding.fabAddStudent.setOnClickListener(v ->
                    startActivity(new Intent(requireContext(), AddEditStudentActivity.class)));
        } else {
            binding.fabAddStudent.setVisibility(View.GONE);
        }

        TextWatcher filterWatcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                reloadStudents();
            }
        };
        binding.etSearchStudent.addTextChangedListener(filterWatcher);
        binding.etFilterRoom.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                reloadStudents();
                return true;
            }
            return false;
        });
        binding.etFilterRoom.addTextChangedListener(filterWatcher);

        observeStudents();
        reloadStudents();
    }

    private void reloadStudents() {
        String keyword = binding.etSearchStudent.getText() != null
                ? binding.etSearchStudent.getText().toString().trim() : "";
        String roomId = binding.etFilterRoom.getText() != null
                ? binding.etFilterRoom.getText().toString().trim() : "";
        viewModel.loadStudents(roomId.isEmpty() ? null : roomId, keyword.isEmpty() ? null : keyword);
    }

    private void observeStudents() {
        viewModel.getStudentsState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbStudentsLoading.setVisibility(View.VISIBLE);
                binding.tvStudentsEmpty.setVisibility(View.GONE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                binding.pbStudentsLoading.setVisibility(View.GONE);
                List<Student> list = resource.getData() != null
                        ? resource.getData() : Collections.emptyList();
                adapter.submitList(list);
                binding.tvStudentsEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbStudentsLoading.setVisibility(View.GONE);
                Toast.makeText(requireContext(), mapError(resource.getMessage()), Toast.LENGTH_LONG).show();
            }
        });
    }

    @NonNull
    private String mapError(@Nullable String code) {
        if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
            return "Bạn không có quyền xem toàn bộ danh sách sinh viên.";
        }
        if (Constants.ERR_FAILED_PRECONDITION.equals(code)) {
            return "Thiếu Composite Index Firestore (roomId + name).";
        }
        return code != null ? code : "Không thể tải danh sách sinh viên.";
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
