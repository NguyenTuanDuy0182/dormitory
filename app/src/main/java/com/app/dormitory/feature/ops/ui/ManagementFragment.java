package com.app.dormitory.feature.ops.ui;

import com.app.dormitory.MainActivity;
import com.app.dormitory.R;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;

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

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.ops_fragment_management, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        ImageButton btnBack = view.findViewById(R.id.btn_back_management);
        btnBack.setOnClickListener(v ->
                Toast.makeText(requireContext(), "Trang tổng quan quản lý KTX", Toast.LENGTH_SHORT).show()
        );

        view.findViewById(R.id.card_stat_buildings).setOnClickListener(v ->
                Toast.makeText(requireContext(), "Tổng cộng 25 toà nhà đang hoạt động", Toast.LENGTH_SHORT).show()
        );
        view.findViewById(R.id.card_stat_rooms).setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(MainActivity.TAB_BOOKING);
            }
        });
        view.findViewById(R.id.card_stat_students).setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(MainActivity.TAB_PROFILE);
            }
        });
        view.findViewById(R.id.card_stat_beds).setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(MainActivity.TAB_BOOKING);
            }
        });

        LinearLayout accordionContainer = view.findViewById(R.id.accordion_container);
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
            View sectionView = inflater.inflate(R.layout.ops_item_accordion_section, accordionContainer, false);
            LinearLayout header = sectionView.findViewById(R.id.section_header);
            TextView title = sectionView.findViewById(R.id.section_title);
            ImageView chevron = sectionView.findViewById(R.id.section_chevron);
            LinearLayout childrenContainer = sectionView.findViewById(R.id.section_children_container);

            title.setText(item.title);

            for (String childName : item.children) {
                View childView = inflater.inflate(R.layout.ops_item_accordion_child, childrenContainer, false);
                ImageView childIcon = childView.findViewById(R.id.child_icon);
                TextView childTitle = childView.findViewById(R.id.child_title);
                childTitle.setText(childName);

                if (item.showHomeIcon) {
                    childIcon.setVisibility(View.VISIBLE);
                    ImageViewCompat.setImageTintList(
                            childIcon,
                            ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.nav_inactive))
                    );
                } else {
                    childIcon.setVisibility(View.GONE);
                }

                childView.setOnClickListener(v -> {
                    if (item.showHomeIcon) {
                        Toast.makeText(requireContext(), "Cụm nhà " + childName + " — Khu B", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(requireContext(), item.title + " • " + childName, Toast.LENGTH_SHORT).show();
                    }
                });
                childrenContainer.addView(childView);
            }

            applySectionExpandedState(header, title, chevron, childrenContainer, item.expanded);

            header.setOnClickListener(v -> {
                item.expanded = !item.expanded;
                applySectionExpandedState(header, title, chevron, childrenContainer, item.expanded);
            });

            accordionContainer.addView(sectionView);
        }
    }

    private void applySectionExpandedState(LinearLayout header, TextView title,
                                           ImageView chevron, LinearLayout childrenContainer,
                                           boolean expanded) {
        if (expanded) {
            header.setBackgroundResource(R.drawable.bg_accordion_expanded_header);
            title.setTextColor(ContextCompat.getColor(requireContext(), R.color.primary_blue));
            childrenContainer.setVisibility(View.VISIBLE);
            chevron.setRotation(0f);
        } else {
            header.setBackgroundResource(R.drawable.bg_accordion_collapsed_header);
            title.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
            childrenContainer.setVisibility(View.GONE);
            chevron.setRotation(0f);
        }
    }
}
