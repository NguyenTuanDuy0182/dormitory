package com.app.dormitory.feature.finance.ui;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Pair;
import android.view.LayoutInflater;
import android.view.View;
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
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.FormatUtils;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.FinActivityFeeDetailBinding;
import com.app.dormitory.databinding.FinItemFeeLineBinding;
import com.app.dormitory.feature.finance.viewmodel.FinanceViewModel;
import com.app.dormitory.model.Fee;
import com.app.dormitory.model.FeeLineItem;

import java.util.ArrayList;
import java.util.List;

public class FeeDetailActivity extends AppCompatActivity {

    public static final String EXTRA_FEE_ID = "extra_fee_id";

    private FinActivityFeeDetailBinding binding;
    private FinanceViewModel viewModel;
    private String feeId;
    @Nullable
    private Fee currentFee;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = FinActivityFeeDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootFeeDetail, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        feeId = getIntent().getStringExtra(EXTRA_FEE_ID);
        if (TextUtils.isEmpty(feeId)) {
            finish();
            return;
        }

        viewModel = new ViewModelProvider(this).get(FinanceViewModel.class);
        binding.btnBackFeeDetail.setOnClickListener(v -> finish());

        binding.btnOpenPayFee.setOnClickListener(v -> {
            if (currentFee == null) {
                return;
            }
            double amount = currentFee.getAmount();
            String stuId = currentFee.getStudentId();
            String title = !TextUtils.isEmpty(currentFee.getTitle())
                    ? currentFee.getTitle() : getString(R.string.fin_default_fee_title);
            FeePayDialogFragment.newInstanceForFee(feeId, amount, stuId, title)
                    .show(getSupportFragmentManager(), "fee_pay");
        });

        binding.btnConfirmCollect.setOnClickListener(v -> {
            binding.tvCollectFeeError.setVisibility(View.GONE);
            SessionManager session = SessionManager.getInstance();
            String adminId = !TextUtils.isEmpty(session.getProfileId())
                    ? session.getProfileId() : session.getUid();
            viewModel.confirmFeeCollection(
                    feeId,
                    adminId != null ? adminId : "",
                    null
            );
        });

        getSupportFragmentManager().setFragmentResultListener(
                FeePayDialogFragment.REQUEST_KEY, this, (key, bundle) ->
                        viewModel.loadFeeDetail(feeId));

        observeViewModel();
        viewModel.loadFeeDetail(feeId);
    }

    private void observeViewModel() {
        viewModel.getFeeDetailState().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbFeeDetail.setVisibility(View.VISIBLE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS && resource.getData() != null) {
                binding.pbFeeDetail.setVisibility(View.GONE);
                binding.scrollFeeDetail.setVisibility(View.VISIBLE);
                renderFee(resource.getData());
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbFeeDetail.setVisibility(View.GONE);
                Toast.makeText(
                        this,
                        FormatUtils.mapError(resource.getMessage(), "Lỗi xử lý hóa đơn."),
                        Toast.LENGTH_LONG
                ).show();
            }
        });

        viewModel.getCollectFeeEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                setCollectLoading(true);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                setCollectLoading(false);
                viewModel.consumeCollectFeeEvent();
                Toast.makeText(this, "Đã xác nhận thu tiền thành công", Toast.LENGTH_SHORT).show();
                viewModel.loadFeeDetail(feeId);
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                setCollectLoading(false);
                viewModel.consumeCollectFeeEvent();
                binding.tvCollectFeeError.setText(
                        FormatUtils.mapError(resource.getMessage(), "Xác nhận thu tiền thất bại."));
                binding.tvCollectFeeError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void renderFee(@NonNull Fee fee) {
        currentFee = fee;
        String title = !TextUtils.isEmpty(fee.getTitle())
                ? fee.getTitle() : getString(R.string.fin_default_fee_title);
        String resolvedType = FormatUtils.inferFeeType(fee.getFeeType(), title);
        String typeLabel = FormatUtils.formatFeeTypeLabel(fee.getFeeType(), title);
        String period = FormatUtils.resolveBillingPeriod(
                fee.getBillingPeriod(), fee.getTitle(), fee.getDescription());
        String serial = !TextUtils.isEmpty(fee.getInvoiceSerial()) ? fee.getInvoiceSerial() : "KTX/26E";
        String taxCode = !TextUtils.isEmpty(fee.getTaxCode()) ? fee.getTaxCode() : Constants.DEFAULT_TAX_CODE;

        binding.tvFeeDetailType.setText(typeLabel);
        FormatUtils.applyStatusBadge(binding.tvFeeDetailStatus, fee.getStatus());
        binding.tvFeeDetailTitle.setText(title);
        binding.tvFeeDetailAmountTop.setText(FormatUtils.formatCurrency(fee.getAmount()));

        String reasonSummary = buildReasonSummary(fee, period);
        if (!TextUtils.isEmpty(reasonSummary)) {
            binding.tvFeeDetailReasonSummary.setText(reasonSummary);
            binding.tvFeeDetailReasonSummary.setVisibility(View.VISIBLE);
        } else {
            binding.tvFeeDetailReasonSummary.setVisibility(View.GONE);
        }
        binding.tvFeeDetailSerial.setText("Ký hiệu: " + serial + " • MST: " + taxCode);

        if (!TextUtils.isEmpty(fee.getDescription())) {
            binding.tvFeeDetailDesc.setText(fee.getDescription());
            binding.tvFeeDetailDesc.setVisibility(View.VISIBLE);
        } else {
            binding.tvFeeDetailDesc.setVisibility(View.GONE);
        }

        renderGeneralRows(fee, typeLabel, period, serial, taxCode);
        renderBreakdownCard(fee, resolvedType, title);
        renderPaymentInfoCard(fee);

        boolean isPaid = Constants.STATUS_PAID.equals(fee.getStatus());
        String role = SessionManager.getInstance().getRole();
        binding.tvFeePaidNotice.setVisibility(isPaid ? View.VISIBLE : View.GONE);
        binding.btnOpenPayFee.setVisibility(!isPaid ? View.VISIBLE : View.GONE);
        binding.groupAdminCollect.setVisibility(!isPaid && Constants.ROLE_ADMIN.equals(role)
                ? View.VISIBLE : View.GONE);
    }

    private void renderGeneralRows(@NonNull Fee fee,
                                   @NonNull String typeLabel,
                                   @NonNull String period,
                                   @NonNull String serial,
                                   @NonNull String taxCode) {
        List<Pair<String, String>> rows = new ArrayList<>();
        rows.add(Pair.create("Đơn vị phát hành",
                !TextUtils.isEmpty(fee.getIssuerUnit())
                        ? fee.getIssuerUnit() : Constants.DEFAULT_ISSUER_UNIT));
        rows.add(Pair.create("Mã số thuế (MST)", taxCode));
        rows.add(Pair.create("Ký hiệu / Mã HĐ", serial + " • " + nonEmpty(fee.getFeeId())));
        rows.add(Pair.create("Loại hóa đơn", typeLabel));
        if (!TextUtils.isEmpty(period)) {
            rows.add(Pair.create("Kỳ tính cước", "Tháng " + period));
        }
        if (!TextUtils.isEmpty(fee.getPeriodStartDate()) || !TextUtils.isEmpty(fee.getPeriodEndDate())) {
            String range = "Từ " + nonEmpty(fee.getPeriodStartDate())
                    + " đến " + nonEmpty(fee.getPeriodEndDate());
            rows.add(Pair.create("Thời gian sử dụng", range));
        }
        Integer days = fee.getBillingDays();
        if (days == null) {
            days = FormatUtils.computeBillingDays(fee.getPeriodStartDate(), fee.getPeriodEndDate());
        }
        if (days != null && days > 0) {
            rows.add(Pair.create("Số ngày tính tiền", days + " ngày"));
        }
        rows.add(Pair.create("Phòng / Tòa sử dụng", formatRoomDisplay(fee.getBuilding(), fee.getRoomId())));
        rows.add(Pair.create("Sinh viên / Mã KH", formatStudent(fee.getStudentName(), fee.getStudentId())));
        if (fee.getCreatedTimeMillis() > 0) {
            rows.add(Pair.create("Ngày lập hóa đơn",
                    FormatUtils.formatDateTime(fee.getCreatedTimeMillis())));
        }
        rows.add(Pair.create("Trạng thái", FormatUtils.formatStatusLabel(this, fee.getStatus())));

        FormatUtils.populateInfoRows(
                getLayoutInflater(),
                binding.containerFeeRows,
                R.layout.fin_item_info_row,
                R.id.tv_fin_row_label,
                R.id.tv_fin_row_value,
                R.id.fin_row_divider,
                rows
        );
    }

    private void renderBreakdownCard(@NonNull Fee fee,
                                     @NonNull String resolvedType,
                                     @NonNull String title) {
        Double mentionedKwh = FormatUtils.extractMentionedKwh(
                fee.getDescription() + " " + title);
        Double mentionedWaterM3 = FormatUtils.extractMentionedWaterM3(
                fee.getDescription() + " " + title);

        boolean hasElectricBlock = fee.hasElectricDetails() || mentionedKwh != null;
        if (hasElectricBlock) {
            binding.groupElectricDetails.setVisibility(View.VISIBLE);
            binding.tvElectricSectionTitle.setText("1. " + getString(R.string.fin_section_electric_meter));
            bindElectricMeterTable(fee);
            FormatUtils.populateInfoRows(
                    getLayoutInflater(),
                    binding.containerElectricRows,
                    R.layout.fin_item_info_row,
                    R.id.tv_fin_row_label,
                    R.id.tv_fin_row_value,
                    R.id.fin_row_divider,
                    buildElectricRows(fee, mentionedKwh)
            );
        } else {
            binding.groupElectricDetails.setVisibility(View.GONE);
        }

        boolean hasWaterBlock = fee.hasWaterDetails() || mentionedWaterM3 != null;
        if (hasWaterBlock) {
            binding.groupWaterDetails.setVisibility(View.VISIBLE);
            String prefix = hasElectricBlock ? "2. " : "1. ";
            binding.tvWaterSectionTitle.setText(prefix + getString(R.string.fin_section_water_meter));
            bindWaterMeterTable(fee);
            FormatUtils.populateInfoRows(
                    getLayoutInflater(),
                    binding.containerWaterRows,
                    R.layout.fin_item_info_row,
                    R.id.tv_fin_row_label,
                    R.id.tv_fin_row_value,
                    R.id.fin_row_divider,
                    buildWaterRows(fee, mentionedWaterM3)
            );
        } else {
            binding.groupWaterDetails.setVisibility(View.GONE);
        }

        List<FeeLineItem> lineItems = resolveLineItems(fee, title);
        populateLineItems(lineItems);

        Integer share = fee.getRoomShareCount();
        if (share != null && share > 1 && fee.getRoomTotalAmount() != null
                && fee.getRoomTotalAmount() > fee.getAmount()) {
            binding.layoutRoomTotalRow.setVisibility(View.VISIBLE);
            binding.tvFeeRoomTotal.setText(
                    FormatUtils.formatCurrency(fee.getRoomTotalAmount())
                            + " (chia " + share + " SV)");
        } else {
            binding.layoutRoomTotalRow.setVisibility(View.GONE);
        }

        binding.tvFeeBreakdownTotal.setText(FormatUtils.formatCurrency(fee.getAmount()));

        String amountWords = !TextUtils.isEmpty(fee.getAmountInWords())
                ? fee.getAmountInWords()
                : FormatUtils.formatAmountInWords(fee.getAmount());
        binding.tvFeeDetailAmountWords.setText("Số tiền viết bằng chữ: " + amountWords + ".");

        boolean isMeterCategory = Constants.FEE_TYPE_ELECTRICITY.equals(resolvedType)
                || Constants.FEE_TYPE_WATER.equals(resolvedType)
                || Constants.FEE_TYPE_UTILITY.equals(resolvedType);
        binding.tvFeeLegacyNote.setVisibility(
                isMeterCategory && !hasElectricBlock && !hasWaterBlock ? View.VISIBLE : View.GONE);
    }

    private void bindElectricMeterTable(@NonNull Fee fee) {
        if (fee.getElectricOldIndex() == null || fee.getElectricNewIndex() == null) {
            binding.tableElectricMeter.setVisibility(View.GONE);
            return;
        }
        binding.tableElectricMeter.setVisibility(View.VISIBLE);
        binding.tvElecTblCode.setText(!TextUtils.isEmpty(fee.getElectricMeterCode())
                ? fee.getElectricMeterCode() : "CT-Phòng");
        binding.tvElecTblOld.setText(FormatUtils.formatNumber(fee.getElectricOldIndex()));
        binding.tvElecTblNew.setText(FormatUtils.formatNumber(fee.getElectricNewIndex()));
        binding.tvElecTblMult.setText(FormatUtils.formatNumber(fee.getEffectiveElectricMultiplier()));
        Double usage = fee.getElectricUsage();
        binding.tvElecTblUsage.setText(usage != null ? FormatUtils.formatNumber(usage) + " kWh" : "—");
    }

    private void bindWaterMeterTable(@NonNull Fee fee) {
        if (fee.getWaterOldIndex() == null || fee.getWaterNewIndex() == null) {
            binding.tableWaterMeter.setVisibility(View.GONE);
            return;
        }
        binding.tableWaterMeter.setVisibility(View.VISIBLE);
        binding.tvWaterTblCode.setText(!TextUtils.isEmpty(fee.getWaterMeterCode())
                ? fee.getWaterMeterCode() : "ĐH-Phòng");
        binding.tvWaterTblOld.setText(FormatUtils.formatNumber(fee.getWaterOldIndex()));
        binding.tvWaterTblNew.setText(FormatUtils.formatNumber(fee.getWaterNewIndex()));
        Double usage = fee.getWaterUsage();
        binding.tvWaterTblUsage.setText(usage != null ? FormatUtils.formatNumber(usage) + " m³" : "—");
    }

    @NonNull
    private List<Pair<String, String>> buildElectricRows(@NonNull Fee fee,
                                                         @Nullable Double mentionedKwh) {
        List<Pair<String, String>> rows = new ArrayList<>();
        Double usage = fee.getElectricUsage();
        if (usage != null) {
            rows.add(Pair.create("Điện năng tiêu thụ", FormatUtils.formatNumber(usage) + " kWh"));
        } else if (mentionedKwh != null) {
            rows.add(Pair.create("Điện năng tiêu thụ", FormatUtils.formatNumber(mentionedKwh) + " kWh"));
        }
        if (fee.getElectricUnitPrice() != null) {
            rows.add(Pair.create("Đơn giá điện",
                    FormatUtils.formatCurrency(fee.getElectricUnitPrice()) + "/kWh"));
        }
        Double subtotal = fee.getEffectiveElectricSubtotal();
        if (subtotal != null) {
            String formula = (usage != null && fee.getElectricUnitPrice() != null)
                    ? FormatUtils.formatNumber(usage) + " kWh × "
                    + FormatUtils.formatCurrency(fee.getElectricUnitPrice()) + " = "
                    : "";
            rows.add(Pair.create("Tiền điện chưa thuế GTGT",
                    formula + FormatUtils.formatCurrency(subtotal)));
        }
        if (fee.getElectricVatRate() != null) {
            if (fee.getElectricVatRate() > 0) {
                Double vatAmt = fee.getEffectiveElectricVatAmount();
                String vatLabel = "Thuế GTGT (" + FormatUtils.formatNumber(fee.getElectricVatRate()) + "%)";
                rows.add(Pair.create(vatLabel,
                        vatAmt != null ? FormatUtils.formatCurrency(vatAmt) : "—"));
            } else {
                rows.add(Pair.create("Thuế GTGT (VAT)", "Đã bao gồm trong đơn giá"));
            }
        }
        Integer share = fee.getRoomShareCount();
        if (share != null && share > 1) {
            Double roomElectricTotal = fee.getEffectiveElectricRoomTotal();
            if (roomElectricTotal != null) {
                rows.add(Pair.create("Tổng tiền điện phòng",
                        FormatUtils.formatCurrency(roomElectricTotal)));
            }
            rows.add(Pair.create("Chia đều theo phòng", share + " sinh viên"));
        }
        Double electricAmount = fee.getEffectiveElectricAmount();
        if (electricAmount != null) {
            rows.add(Pair.create(
                    share != null && share > 1 ? "Thành tiền điện (phần SV)" : "Thành tiền điện",
                    FormatUtils.formatCurrency(electricAmount)));
        }
        return rows;
    }

    @NonNull
    private List<Pair<String, String>> buildWaterRows(@NonNull Fee fee,
                                                      @Nullable Double mentionedM3) {
        List<Pair<String, String>> rows = new ArrayList<>();
        Double usage = fee.getWaterUsage();
        if (usage != null) {
            rows.add(Pair.create("Lượng nước tiêu thụ", FormatUtils.formatNumber(usage) + " m³"));
        } else if (mentionedM3 != null) {
            rows.add(Pair.create("Lượng nước tiêu thụ", FormatUtils.formatNumber(mentionedM3) + " m³"));
        }
        if (fee.getWaterUnitPrice() != null) {
            rows.add(Pair.create("Đơn giá nước sạch",
                    FormatUtils.formatCurrency(fee.getWaterUnitPrice()) + "/m³"));
        }
        Double subtotal = fee.getEffectiveWaterSubtotal();
        if (subtotal != null) {
            String formula = (usage != null && fee.getWaterUnitPrice() != null)
                    ? FormatUtils.formatNumber(usage) + " m³ × "
                    + FormatUtils.formatCurrency(fee.getWaterUnitPrice()) + " = "
                    : "";
            rows.add(Pair.create("Tiền nước chưa thuế",
                    formula + FormatUtils.formatCurrency(subtotal)));
        }
        if (fee.getWaterEnvFee() != null && fee.getWaterEnvFee() > 0) {
            rows.add(Pair.create("Phí BVMT / Thoát nước",
                    FormatUtils.formatCurrency(fee.getWaterEnvFee())));
        }
        if (fee.getWaterVatRate() != null) {
            if (fee.getWaterVatRate() > 0) {
                Double vatAmt = fee.getEffectiveWaterVatAmount();
                String vatLabel = "Thuế GTGT (" + FormatUtils.formatNumber(fee.getWaterVatRate()) + "%)";
                rows.add(Pair.create(vatLabel,
                        vatAmt != null ? FormatUtils.formatCurrency(vatAmt) : "—"));
            } else {
                rows.add(Pair.create("Thuế GTGT & phí BVMT", "Đã bao gồm trong đơn giá"));
            }
        }
        Integer share = fee.getRoomShareCount();
        if (share != null && share > 1) {
            Double roomWaterTotal = fee.getEffectiveWaterRoomTotal();
            if (roomWaterTotal != null) {
                rows.add(Pair.create("Tổng tiền nước phòng",
                        FormatUtils.formatCurrency(roomWaterTotal)));
            }
            rows.add(Pair.create("Chia đều theo phòng", share + " sinh viên"));
        }
        Double waterAmount = fee.getEffectiveWaterAmount();
        if (waterAmount != null) {
            rows.add(Pair.create(
                    share != null && share > 1 ? "Thành tiền nước (phần SV)" : "Thành tiền nước",
                    FormatUtils.formatCurrency(waterAmount)));
        }
        return rows;
    }

    @NonNull
    private List<FeeLineItem> resolveLineItems(@NonNull Fee fee, @NonNull String fallbackTitle) {
        if (fee.getItems() != null && !fee.getItems().isEmpty()) {
            return fee.getItems();
        }
        List<FeeLineItem> derived = new ArrayList<>();
        Double electricAmt = fee.getEffectiveElectricAmount();
        Double waterAmt = fee.getEffectiveWaterAmount();

        if (electricAmt != null) {
            String detail = buildUtilityLineDetail(
                    fee.getElectricOldIndex(),
                    fee.getElectricNewIndex(),
                    fee.getElectricUsage(),
                    fee.getElectricUnitPrice(),
                    fee.getRoomShareCount(),
                    "kWh"
            );
            derived.add(new FeeLineItem("Tiền điện tiêu thụ", detail, electricAmt));
        }
        if (waterAmt != null) {
            String detail = buildUtilityLineDetail(
                    fee.getWaterOldIndex(),
                    fee.getWaterNewIndex(),
                    fee.getWaterUsage(),
                    fee.getWaterUnitPrice(),
                    fee.getRoomShareCount(),
                    "m³"
            );
            derived.add(new FeeLineItem("Tiền nước sinh hoạt", detail, waterAmt));
        }
        if (derived.isEmpty()) {
            String detail = !TextUtils.isEmpty(fee.getDescription())
                    ? fee.getDescription()
                    : "Khoản thu theo thông báo KTX";
            derived.add(new FeeLineItem(fallbackTitle, detail, fee.getAmount()));
        }
        return derived;
    }

    @NonNull
    private String buildUtilityLineDetail(@Nullable Double oldIdx,
                                          @Nullable Double newIdx,
                                          @Nullable Double usage,
                                          @Nullable Double unitPrice,
                                          @Nullable Integer shareCount,
                                          @NonNull String unit) {
        StringBuilder sb = new StringBuilder();
        if (usage != null) {
            sb.append(FormatUtils.formatNumber(usage)).append(" ").append(unit);
            if (oldIdx != null && newIdx != null) {
                sb.append(" (")
                        .append(FormatUtils.formatNumber(oldIdx))
                        .append(" → ")
                        .append(FormatUtils.formatNumber(newIdx))
                        .append(")");
            }
        }
        if (unitPrice != null) {
            if (sb.length() > 0) {
                sb.append(" × ");
            }
            sb.append(FormatUtils.formatCurrency(unitPrice)).append("/").append(unit);
        }
        if (shareCount != null && shareCount > 1) {
            if (sb.length() > 0) {
                sb.append(" ÷ ");
            }
            sb.append(shareCount).append(" SV");
        }
        return sb.toString();
    }

    private void populateLineItems(@NonNull List<FeeLineItem> items) {
        binding.containerFeeLineItems.removeAllViews();
        LayoutInflater inflater = getLayoutInflater();
        for (int i = 0; i < items.size(); i++) {
            FeeLineItem item = items.get(i);
            FinItemFeeLineBinding rowBinding = FinItemFeeLineBinding.inflate(
                    inflater, binding.containerFeeLineItems, false);
            rowBinding.tvFeeLineName.setText(nonEmpty(item.getName()));
            if (!TextUtils.isEmpty(item.getDetail())) {
                rowBinding.tvFeeLineDetail.setText(item.getDetail());
                rowBinding.tvFeeLineDetail.setVisibility(View.VISIBLE);
            } else {
                rowBinding.tvFeeLineDetail.setVisibility(View.GONE);
            }
            rowBinding.tvFeeLineAmount.setText(FormatUtils.formatCurrency(item.getAmount()));
            rowBinding.finLineDivider.setVisibility(i == items.size() - 1 ? View.GONE : View.VISIBLE);
            binding.containerFeeLineItems.addView(rowBinding.getRoot());
        }
    }

    private void renderPaymentInfoCard(@NonNull Fee fee) {
        List<Pair<String, String>> rows = new ArrayList<>();
        if (!TextUtils.isEmpty(fee.getPaymentMethod())) {
            rows.add(Pair.create("Phương thức", FormatUtils.formatPaymentMethod(fee.getPaymentMethod())));
        }
        if (!TextUtils.isEmpty(fee.getTxRef())) {
            rows.add(Pair.create("Mã thanh toán / GD", fee.getTxRef()));
        }
        if (fee.getSubmittedTimeMillis() > 0) {
            rows.add(Pair.create("Thời gian thanh toán",
                    FormatUtils.formatDateTime(fee.getSubmittedTimeMillis())));
        }
        if (!TextUtils.isEmpty(fee.getAdminId())) {
            String collector = !TextUtils.isEmpty(fee.getAdminName())
                    ? fee.getAdminName() + " (" + fee.getAdminId() + ")"
                    : fee.getAdminId();
            rows.add(Pair.create("Người xác nhận thu", collector));
        }
        if (fee.getCollectedTimeMillis() > 0) {
            rows.add(Pair.create("Thời gian hoàn tất",
                    FormatUtils.formatDateTime(fee.getCollectedTimeMillis())));
        }

        if (rows.isEmpty()) {
            binding.cardFeePaymentInfo.setVisibility(View.GONE);
            return;
        }
        binding.cardFeePaymentInfo.setVisibility(View.VISIBLE);
        FormatUtils.populateInfoRows(
                getLayoutInflater(),
                binding.containerFeePaymentRows,
                R.layout.fin_item_info_row,
                R.id.tv_fin_row_label,
                R.id.tv_fin_row_value,
                R.id.fin_row_divider,
                rows
        );
    }

    @NonNull
    private String buildReasonSummary(@NonNull Fee fee, @NonNull String period) {
        StringBuilder sb = new StringBuilder();
        Double elecUsage = fee.getElectricUsage();
        Double waterUsage = fee.getWaterUsage();
        if (elecUsage != null) {
            sb.append("Dùng ").append(FormatUtils.formatNumber(elecUsage)).append(" kWh điện");
        }
        if (waterUsage != null) {
            if (sb.length() > 0) {
                sb.append(" • ");
            }
            sb.append("Dùng ").append(FormatUtils.formatNumber(waterUsage)).append(" m³ nước");
        }
        if (fee.getRoomShareCount() != null && fee.getRoomShareCount() > 1) {
            if (sb.length() > 0) {
                sb.append(" • ");
            }
            sb.append("Chia ").append(fee.getRoomShareCount()).append(" SV");
        }
        if (!TextUtils.isEmpty(period)) {
            if (sb.length() > 0) {
                sb.append(" • ");
            }
            sb.append("Kỳ ").append(period);
            Integer days = fee.getBillingDays() != null
                    ? fee.getBillingDays()
                    : FormatUtils.computeBillingDays(fee.getPeriodStartDate(), fee.getPeriodEndDate());
            if (days != null && days > 0) {
                sb.append(" (").append(days).append(" ngày)");
            }
        }
        return sb.toString();
    }

    @NonNull
    private String formatRoomDisplay(@Nullable String building, @Nullable String roomId) {
        if (!TextUtils.isEmpty(building) && !TextUtils.isEmpty(roomId)) {
            return "Tòa " + building + " • Phòng " + roomId;
        }
        if (!TextUtils.isEmpty(roomId)) {
            return "Phòng " + roomId;
        }
        return "Chưa gắn phòng";
    }

    @NonNull
    private String formatStudent(@Nullable String name, @Nullable String id) {
        if (!TextUtils.isEmpty(name) && !TextUtils.isEmpty(id)) {
            return name + " (" + id + ")";
        }
        return !TextUtils.isEmpty(name) ? name : nonEmpty(id);
    }

    private void setCollectLoading(boolean loading) {
        binding.btnConfirmCollect.setClickable(!loading);
        binding.btnConfirmCollect.setFocusable(!loading);
        binding.btnConfirmCollect.setAlpha(loading ? 0.85f : 1f);
        binding.btnConfirmCollect.setText(loading ? "" : getString(R.string.fin_btn_confirm_collect));
        binding.pbConfirmCollect.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    @NonNull
    private String nonEmpty(@Nullable String val) {
        return !TextUtils.isEmpty(val) ? val : "—";
    }
}
