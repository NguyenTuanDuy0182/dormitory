package com.app.dormitory.feature.ops.ui;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;

import com.app.dormitory.MainActivity;
import com.app.dormitory.R;
import com.app.dormitory.databinding.OpsFragmentManagementBinding;
import com.app.dormitory.databinding.OpsItemAccordionChildBinding;
import com.app.dormitory.databinding.OpsItemAccordionSectionBinding;
import com.app.dormitory.feature.finance.ui.FinanceHubFragment;

import java.util.Arrays;
import java.util.List;

public class ManagementFragment extends Fragment {

    private static class AccordionItem {
        final String title;
        final List<String> children;
        final boolean showHomeIcon;
        boolean expanded;

        AccordionItem(String title, List<String> children, boolean showHomeIcon, boolean expanded) {
            this.title = title;
            this.children = children;
            this.showHomeIcon = showHomeIcon;
            this.expanded = expanded;
        }
    }

    private OpsFragmentManagementBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = OpsFragmentManagementBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.btnBackManagement.setOnClickListener(v ->
                Toast.makeText(requireContext(), "Trang tổng quan quản lý KTX", Toast.LENGTH_SHORT).show()
        );

        binding.cardStatBuildings.setOnClickListener(v ->
                Toast.makeText(requireContext(), "Tổng cộng 25 toà nhà đang hoạt động", Toast.LENGTH_SHORT).show()
        );
        binding.cardStatRooms.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(MainActivity.TAB_BOOKING);
            }
        });
        binding.cardStatStudents.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(MainActivity.TAB_PROFILE);
            }
        });
        binding.cardStatBeds.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(MainActivity.TAB_BOOKING);
            }
        });

        List<AccordionItem> items = Arrays.asList(
                new AccordionItem("Cụm/Nhà/Phòng", Arrays.asList("BA", "BB", "BC", "BD", "BE"), true, true),
                new AccordionItem("Người dùng", Arrays.asList("Ban quản lý KTX", "Quản trị hệ thống", "Nhân viên kỹ thuật"), false, false),
                new AccordionItem("Sinh viên", Arrays.asList("Danh sách nội trú", "Hồ sơ đăng ký mới", "Chuyển phòng / Trả phòng"), false, false),
                new AccordionItem("Khảo sát", Arrays.asList("Khảo sát hài lòng HK1", "Góp ý dịch vụ KTX"), false, false),
                new AccordionItem("Điểm rèn luyện", Arrays.asList("Đánh giá nội trú", "Khen thưởng & Kỷ luật"), false, false),
                new AccordionItem("Hoá đơn", Arrays.asList("Hoá đơn tiền phòng", "Hoá đơn điện nước"), false, false),
                new AccordionItem("Yêu cầu sửa chữa", Arrays.asList("Yêu cầu chờ xử lý", "Lịch sử bảo trì thiết bị"), false, false)
        );

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (AccordionItem item : items) {
            OpsItemAccordionSectionBinding sectionBinding =
                    OpsItemAccordionSectionBinding.inflate(inflater, binding.accordionContainer, false);
            sectionBinding.sectionTitle.setText(item.title);

            for (String childName : item.children) {
                OpsItemAccordionChildBinding childBinding =
                        OpsItemAccordionChildBinding.inflate(inflater, sectionBinding.sectionChildrenContainer, false);
                childBinding.childTitle.setText(childName);

                if (item.showHomeIcon) {
                    childBinding.childIcon.setVisibility(View.VISIBLE);
                    ImageViewCompat.setImageTintList(
                            childBinding.childIcon,
                            ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.nav_inactive))
                    );
                } else {
                    childBinding.childIcon.setVisibility(View.GONE);
                }

                childBinding.getRoot().setOnClickListener(v -> {
                    if (getActivity() instanceof MainActivity) {
                        MainActivity host = (MainActivity) getActivity();
                        if ("Cụm/Nhà/Phòng".equals(item.title)) {
                            host.openRooms();
                            return;
                        }
                        if ("Người dùng".equals(item.title)) {
                            host.openStaffDirectory();
                            return;
                        }
                        if ("Sinh viên".equals(item.title)) {
                            host.openStudents();
                            return;
                        }
                        if ("Hoá đơn".equals(item.title)) {
                            host.openFinance(FinanceHubFragment.TAB_FEES);
                            return;
                        }
                        if ("Điểm rèn luyện".equals(item.title)) {
                            host.openFinance(FinanceHubFragment.TAB_PENALTIES);
                            return;
                        }
                        if ("Yêu cầu sửa chữa".equals(item.title)) {
                            host.openComplaints();
                            return;
                        }
                    }
                    Toast.makeText(requireContext(), item.title + " • " + childName, Toast.LENGTH_SHORT).show();
                });
                sectionBinding.sectionChildrenContainer.addView(childBinding.getRoot());
            }

            applySectionExpandedState(sectionBinding, item.expanded);

            sectionBinding.sectionHeader.setOnClickListener(v -> {
                item.expanded = !item.expanded;
                applySectionExpandedState(sectionBinding, item.expanded);
            });

            binding.accordionContainer.addView(sectionBinding.getRoot());
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void applySectionExpandedState(OpsItemAccordionSectionBinding sectionBinding, boolean expanded) {
        if (expanded) {
            sectionBinding.sectionHeader.setBackgroundResource(R.drawable.bg_accordion_expanded_header);
            sectionBinding.sectionTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.primary_blue));
            sectionBinding.sectionChildrenContainer.setVisibility(View.VISIBLE);
            sectionBinding.sectionChevron.setRotation(0f);
        } else {
            sectionBinding.sectionHeader.setBackgroundResource(R.drawable.bg_accordion_collapsed_header);
            sectionBinding.sectionTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
            sectionBinding.sectionChildrenContainer.setVisibility(View.GONE);
            sectionBinding.sectionChevron.setRotation(0f);
        }
    }
}
