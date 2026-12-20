package com.app.dormitory.feature.residence.ui;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.databinding.ResFragmentVehicleListBinding;
import com.app.dormitory.feature.residence.ui.adapter.VehicleAdapter;
import com.app.dormitory.feature.residence.viewmodel.ResidenceViewModel;
import com.app.dormitory.model.Vehicle;

import java.util.Collections;
import java.util.List;

public class VehicleListFragment extends Fragment {

    private ResFragmentVehicleListBinding binding;
    private ResidenceViewModel viewModel;
    private VehicleAdapter adapter;

    @Nullable
    private String selectedStatus = null;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = ResFragmentVehicleListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(ResidenceViewModel.class);

        adapter = new VehicleAdapter(true, new VehicleAdapter.OnVehicleActionListener() {
            @Override
            public void onItemClick(@NonNull Vehicle vehicle) {
                showDetail(vehicle);
            }

            @Override
            public void onApprove(@NonNull Vehicle vehicle) {
                viewModel.reviewVehicle(vehicle.getVehicleId(), Constants.STATUS_APPROVED, null);
            }

            @Override
            public void onReject(@NonNull Vehicle vehicle) {
                promptReject(vehicle);
            }

            @Override
            public void onDelete(@NonNull Vehicle vehicle) {
                viewModel.deleteVehicle(vehicle.getVehicleId());
            }
        });

        binding.rvVehicles.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvVehicles.setAdapter(adapter);

        binding.chipGroupVehicleStatus.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            int id = checkedIds.get(0);
            if (id == R.id.chip_vehicle_pending) {
                selectedStatus = Constants.STATUS_PENDING;
            } else if (id == R.id.chip_vehicle_approved) {
                selectedStatus = Constants.STATUS_APPROVED;
            } else if (id == R.id.chip_vehicle_rejected) {
                selectedStatus = Constants.STATUS_REJECTED;
            } else {
                selectedStatus = null;
            }
            viewModel.loadVehicles(null, selectedStatus);
        });

        observeViewModel();
        viewModel.loadVehicles(null, selectedStatus);
    }

    private void observeViewModel() {
        viewModel.getVehiclesState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbVehiclesLoading.setVisibility(View.VISIBLE);
                binding.tvVehiclesEmpty.setVisibility(View.GONE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                binding.pbVehiclesLoading.setVisibility(View.GONE);
                List<Vehicle> list = resource.getData() != null
                        ? resource.getData() : Collections.emptyList();
                adapter.submitList(list);
                binding.tvVehiclesEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbVehiclesLoading.setVisibility(View.GONE);
                binding.tvVehiclesEmpty.setVisibility(View.VISIBLE);
                Toast.makeText(requireContext(),
                        resource.getMessage() != null ? resource.getMessage() : "Không thể tải danh sách xe.",
                        Toast.LENGTH_LONG).show();
            }
        });

        viewModel.getReviewVehicleEvent().observe(getViewLifecycleOwner(), resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.SUCCESS) {
                viewModel.consumeReviewVehicleEvent();
                Toast.makeText(requireContext(), "Đã cập nhật trạng thái duyệt xe", Toast.LENGTH_SHORT).show();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                viewModel.consumeReviewVehicleEvent();
                Toast.makeText(requireContext(),
                        resource.getMessage() != null ? resource.getMessage() : "Cập nhật thất bại.",
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void showDetail(@NonNull Vehicle v) {
        StringBuilder msg = new StringBuilder();
        msg.append("Sinh viên: ").append(nonEmpty(v.getStudentName())).append("\n");
        msg.append("Biển số: ").append(nonEmpty(v.getRegistrationNo())).append("\n");
        msg.append("GPLX: ").append(nonEmpty(v.getLicense())).append("\n");
        msg.append("Bảo hiểm: ").append(nonEmpty(v.getInsurance())).append("\n");
        msg.append("Mã kiểm định: ").append(nonEmpty(v.getPuc())).append("\n");
        msg.append("Ngày đăng ký: ").append(nonEmpty(v.getRegistrationDate())).append("\n");
        msg.append("Trạng thái: ").append(VehicleAdapter.formatStatus(requireContext(), v.getStatus()));
        if (!TextUtils.isEmpty(v.getReviewNote())) {
            msg.append("\nGhi chú: ").append(v.getReviewNote());
        }
        new AlertDialog.Builder(requireContext())
                .setTitle(nonEmpty(v.getRegistrationNo()))
                .setMessage(msg.toString())
                .setPositiveButton("Đóng", null)
                .show();
    }

    private void promptReject(@NonNull Vehicle vehicle) {
        EditText input = new EditText(requireContext());
        input.setHint("Lý do từ chối (tùy chọn)");
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        input.setPadding(pad, pad / 2, pad, pad / 2);
        new AlertDialog.Builder(requireContext())
                .setTitle("Từ chối đăng ký xe")
                .setView(input)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.res_btn_reject_vehicle, (d, w) ->
                        viewModel.reviewVehicle(vehicle.getVehicleId(), Constants.STATUS_REJECTED,
                                input.getText() != null ? input.getText().toString().trim() : null))
                .show();
    }

    @NonNull
    private String nonEmpty(@Nullable String value) {
        return !TextUtils.isEmpty(value) ? value : "—";
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
