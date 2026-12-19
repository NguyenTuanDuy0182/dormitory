package com.app.dormitory.feature.finance.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.core.Constants;
import com.app.dormitory.core.FormatUtils;
import com.app.dormitory.core.Resource;
import com.app.dormitory.databinding.FinActivityCreateFeeBinding;
import com.app.dormitory.feature.finance.viewmodel.FinanceViewModel;
import com.app.dormitory.model.Fee;
import com.app.dormitory.model.FeeLineItem;
import com.google.android.material.textfield.TextInputLayout;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CreateFeeActivity extends AppCompatActivity {

    private static final String[] FEE_TYPE_CODES = {
            Constants.FEE_TYPE_ELECTRICITY,
            Constants.FEE_TYPE_WATER,
            Constants.FEE_TYPE_ROOM,
            Constants.FEE_TYPE_SERVICE,
            Constants.FEE_TYPE_INTERNET,
            Constants.FEE_TYPE_OTHER
    };

    private static final String[] FEE_TYPE_LABELS = {
            "Tiền điện",
            "Tiền nước",
            "Tiền phòng 12 tháng",
            "Phí dịch vụ",
            "Phí Internet",
            "Khoản thu khác"
    };

    private static final DateTimeFormatter VN_DATE_FMT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT);

    private FinActivityCreateFeeBinding binding;
    private FinanceViewModel viewModel;
    private int selectedTypeIndex = 0;
    private boolean titleManuallyEdited = false;
    private boolean programmaticTextUpdate = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = FinActivityCreateFeeBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootCreateFee, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        viewModel = new ViewModelProvider(this).get(FinanceViewModel.class);

        binding.btnBackCreateFee.setOnClickListener(v -> finish());
        binding.btnSubmitCreateFee.setOnClickListener(v -> submitFee());

        LocalDate today = LocalDate.now();
        binding.etFeeBillingPeriod.setText(
                String.format(Locale.ROOT, "%02d/%04d", today.getMonthValue(), today.getYear()));
        binding.etFeeTaxCode.setText(Constants.DEFAULT_TAX_CODE);
        LocalDate startOfMonth = today.withDayOfMonth(1);
        LocalDate endOfMonth = today.withDayOfMonth(today.lengthOfMonth());
        binding.etPeriodStart.setText(startOfMonth.format(VN_DATE_FMT));
        binding.etPeriodEnd.setText(endOfMonth.format(VN_DATE_FMT));
        updateBillingDaysFromDates();

        setupFeeTypeSelector();
        setupAutoCalculators();

        viewModel.getCreateFeeEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                setLoading(true);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                setLoading(false);
                viewModel.consumeCreateFeeEvent();
                Toast.makeText(this, "Đã tạo hóa đơn mới", Toast.LENGTH_SHORT).show();
                finish();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                setLoading(false);
                viewModel.consumeCreateFeeEvent();
                binding.tvCreateFeeError.setText(
                        FormatUtils.mapError(resource.getMessage(), "Không thể tạo hóa đơn."));
                binding.tvCreateFeeError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void setupFeeTypeSelector() {
        ArrayAdapter<String> typeAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, FEE_TYPE_LABELS);
        binding.actvFeeType.setAdapter(typeAdapter);
        binding.actvFeeType.setText(FEE_TYPE_LABELS[0], false);
        binding.actvFeeType.setOnItemClickListener((parent, view, position, id) -> {
            selectedTypeIndex = position;
            applyFeeTypeVisibility();
            updateSuggestedTitle();
            recalculateMeterTotals();
        });

        applyFeeTypeVisibility();
        updateSuggestedTitle();
    }

    private void setupAutoCalculators() {
        binding.etFeeTitle.addTextChangedListener(new SimpleAfterWatcher(() -> {
            if (!programmaticTextUpdate) {
                titleManuallyEdited = !TextUtils.isEmpty(readText(binding.etFeeTitle));
            }
        }));
        binding.etFeeBillingPeriod.addTextChangedListener(
                new SimpleAfterWatcher(this::updateSuggestedTitle));
        SimpleAfterWatcher dateRangeWatcher = new SimpleAfterWatcher(this::updateBillingDaysFromDates);
        binding.etPeriodStart.addTextChangedListener(dateRangeWatcher);
        binding.etPeriodEnd.addTextChangedListener(dateRangeWatcher);

        SimpleAfterWatcher meterWatcher = new SimpleAfterWatcher(this::recalculateMeterTotals);
        binding.etElectricOldIndex.addTextChangedListener(meterWatcher);
        binding.etElectricNewIndex.addTextChangedListener(meterWatcher);
        binding.etElectricMultiplier.addTextChangedListener(meterWatcher);
        binding.etElectricUnitPrice.addTextChangedListener(meterWatcher);
        binding.etElectricVat.addTextChangedListener(meterWatcher);
        binding.etWaterOldIndex.addTextChangedListener(meterWatcher);
        binding.etWaterNewIndex.addTextChangedListener(meterWatcher);
        binding.etWaterUnitPrice.addTextChangedListener(meterWatcher);
        binding.etWaterEnvFee.addTextChangedListener(meterWatcher);
        binding.etWaterVat.addTextChangedListener(meterWatcher);
    }

    private void applyFeeTypeVisibility() {
        String code = FEE_TYPE_CODES[selectedTypeIndex];
        boolean showElectric = Constants.FEE_TYPE_ELECTRICITY.equals(code);
        boolean showWater = Constants.FEE_TYPE_WATER.equals(code);

        binding.groupCreateElectric.setVisibility(showElectric ? View.VISIBLE : View.GONE);
        binding.groupCreateWater.setVisibility(showWater ? View.VISIBLE : View.GONE);

        // Room fees always default to a 12-month billing period
        if (Constants.FEE_TYPE_ROOM.equals(code)) {
            int year = LocalDate.now().getYear();
            LocalDate start = LocalDate.of(year, 9, 1);
            LocalDate end = LocalDate.of(year + 1, 8, 31);
            binding.etFeeBillingPeriod.setText(year + " - " + (year + 1));
            binding.etPeriodStart.setText(start.format(VN_DATE_FMT));
            binding.etPeriodEnd.setText(end.format(VN_DATE_FMT));
            updateBillingDaysFromDates();
        }
    }

    private void updateSuggestedTitle() {
        if (titleManuallyEdited) {
            return;
        }
        String code = FEE_TYPE_CODES[selectedTypeIndex];
        String period = readText(binding.etFeeBillingPeriod);
        String suggested;
        switch (code) {
            case Constants.FEE_TYPE_ELECTRICITY:
                suggested = !TextUtils.isEmpty(period) ? "Tiền điện tháng " + period : "Tiền điện";
                break;
            case Constants.FEE_TYPE_WATER:
                suggested = !TextUtils.isEmpty(period) ? "Tiền nước tháng " + period : "Tiền nước";
                break;
            case Constants.FEE_TYPE_ROOM:
                suggested = "Tiền phòng KTX 12 tháng";
                break;
            case Constants.FEE_TYPE_SERVICE:
                suggested = !TextUtils.isEmpty(period) ? "Phí dịch vụ tháng " + period : "Phí dịch vụ";
                break;
            case Constants.FEE_TYPE_INTERNET:
                suggested = !TextUtils.isEmpty(period) ? "Phí Internet tháng " + period : "Phí Internet";
                break;
            default:
                suggested = !TextUtils.isEmpty(period) ? "Khoản thu KTX tháng " + period : "Khoản thu KTX";
                break;
        }
        programmaticTextUpdate = true;
        binding.etFeeTitle.setText(suggested);
        programmaticTextUpdate = false;
    }

    private void recalculateMeterTotals() {
        String code = FEE_TYPE_CODES[selectedTypeIndex];
        boolean showElectric = Constants.FEE_TYPE_ELECTRICITY.equals(code);
        boolean showWater = Constants.FEE_TYPE_WATER.equals(code);

        double roomTotal = 0;
        boolean hasComputed = false;

        if (showElectric) {
            Double elecRoom = updateElectricPreview();
            if (elecRoom != null) {
                roomTotal += elecRoom;
                hasComputed = true;
            }
        } else {
            binding.tvElectricCalcPreview.setVisibility(View.GONE);
        }

        if (showWater) {
            Double waterRoom = updateWaterPreview();
            if (waterRoom != null) {
                roomTotal += waterRoom;
                hasComputed = true;
            }
        } else {
            binding.tvWaterCalcPreview.setVisibility(View.GONE);
        }

        if (hasComputed && roomTotal > 0) {
            binding.etFeeAmount.setText(String.valueOf(Math.round(roomTotal)));
            binding.tilFeeAmount.setError(null);
        }
    }

    @Nullable
    private Double updateElectricPreview() {
        Double oldIdx = parseOptionalDouble(binding.etElectricOldIndex);
        Double newIdx = parseOptionalDouble(binding.etElectricNewIndex);
        Double price = parseOptionalDouble(binding.etElectricUnitPrice);
        if (oldIdx == null || newIdx == null || price == null || newIdx < oldIdx || price <= 0) {
            binding.tvElectricCalcPreview.setVisibility(View.GONE);
            return null;
        }
        double mult = nonNegativeOrDefault(parseOptionalDouble(binding.etElectricMultiplier), 1.0);
        if (mult <= 0) {
            mult = 1.0;
        }
        double vatRate = nonNegativeOrDefault(parseOptionalDouble(binding.etElectricVat), 0.0);
        double usage = (newIdx - oldIdx) * mult;
        double subtotal = Math.round(usage * price);
        double vatAmt = Math.round(subtotal * vatRate / 100.0);
        double roomTotal = subtotal + vatAmt;

        StringBuilder msg = new StringBuilder();
        msg.append("Tiêu thụ: ").append(FormatUtils.formatNumber(usage)).append(" kWh");
        if (vatRate > 0) {
            msg.append(" · VAT: ").append(FormatUtils.formatCurrency(vatAmt));
        }
        msg.append(" · Tổng: ").append(FormatUtils.formatCurrency(roomTotal));
        binding.tvElectricCalcPreview.setText(msg.toString());
        binding.tvElectricCalcPreview.setVisibility(View.VISIBLE);
        return roomTotal;
    }

    @Nullable
    private Double updateWaterPreview() {
        Double oldIdx = parseOptionalDouble(binding.etWaterOldIndex);
        Double newIdx = parseOptionalDouble(binding.etWaterNewIndex);
        Double price = parseOptionalDouble(binding.etWaterUnitPrice);
        if (oldIdx == null || newIdx == null || price == null || newIdx < oldIdx || price <= 0) {
            binding.tvWaterCalcPreview.setVisibility(View.GONE);
            return null;
        }
        double envFee = nonNegativeOrDefault(parseOptionalDouble(binding.etWaterEnvFee), 0.0);
        double vatRate = nonNegativeOrDefault(parseOptionalDouble(binding.etWaterVat), 0.0);
        double usage = newIdx - oldIdx;
        double subtotal = Math.round(usage * price);
        double vatAmt = Math.round((subtotal + envFee) * vatRate / 100.0);
        double roomTotal = subtotal + envFee + vatAmt;

        StringBuilder msg = new StringBuilder();
        msg.append("Tiêu thụ: ").append(FormatUtils.formatNumber(usage)).append(" m³");
        msg.append(" · Tổng: ").append(FormatUtils.formatCurrency(roomTotal));
        binding.tvWaterCalcPreview.setText(msg.toString());
        binding.tvWaterCalcPreview.setVisibility(View.VISIBLE);
        return roomTotal;
    }

    private void updateBillingDaysFromDates() {
        Integer days = FormatUtils.computeBillingDays(
                readText(binding.etPeriodStart), readText(binding.etPeriodEnd));
        if (days != null && days > 0) {
            binding.etBillingDays.setText(String.valueOf(days));
            binding.tilBillingDays.setError(null);
        }
    }

    private void submitFee() {
        clearAllErrors();

        String studentId = readText(binding.etFeeStudentId);
        String feeType = FEE_TYPE_CODES[selectedTypeIndex];
        String building = readText(binding.etFeeBuilding);
        String roomId = readText(binding.etFeeRoomId);
        String billingPeriod = readText(binding.etFeeBillingPeriod);
        String taxCode = readText(binding.etFeeTaxCode);
        String periodStart = readText(binding.etPeriodStart);
        String periodEnd = readText(binding.etPeriodEnd);
        String billingDaysStr = readText(binding.etBillingDays);
        String title = readText(binding.etFeeTitle);
        String description = readText(binding.etFeeDesc);
        String amountStr = readText(binding.etFeeAmount);

        boolean valid = true;
        if (TextUtils.isEmpty(studentId)) {
            binding.tilFeeStudentId.setError("Vui lòng nhập MSSV hoặc UID sinh viên");
            valid = false;
        }

        MeterInput electricInput = null;
        if (Constants.FEE_TYPE_ELECTRICITY.equals(feeType)) {
            electricInput = validateMeterInputs(
                    binding.etElectricMeterCode,
                    binding.etElectricOldIndex, binding.tilElectricOldIndex,
                    binding.etElectricNewIndex, binding.tilElectricNewIndex,
                    binding.etElectricUnitPrice, binding.tilElectricUnitPrice,
                    binding.etElectricMultiplier, binding.tilElectricMultiplier,
                    binding.etElectricVat, binding.tilElectricVat,
                    null, null
            );
            if (electricInput == null) {
                valid = false;
            }
        }

        MeterInput waterInput = null;
        if (Constants.FEE_TYPE_WATER.equals(feeType)) {
            waterInput = validateMeterInputs(
                    binding.etWaterMeterCode,
                    binding.etWaterOldIndex, binding.tilWaterOldIndex,
                    binding.etWaterNewIndex, binding.tilWaterNewIndex,
                    binding.etWaterUnitPrice, binding.tilWaterUnitPrice,
                    null, null,
                    binding.etWaterVat, binding.tilWaterVat,
                    binding.etWaterEnvFee, binding.tilWaterEnvFee
            );
            if (waterInput == null) {
                valid = false;
            }
        }

        double amount = 0;
        if (TextUtils.isEmpty(amountStr)) {
            binding.tilFeeAmount.setError("Vui lòng nhập số tiền");
            valid = false;
        } else {
            try {
                amount = Double.parseDouble(amountStr);
                if (amount <= 0) {
                    binding.tilFeeAmount.setError("Số tiền phải lớn hơn 0");
                    valid = false;
                }
            } catch (NumberFormatException ex) {
                binding.tilFeeAmount.setError("Số tiền không hợp lệ");
                valid = false;
            }
        }
        if (!valid) {
            return;
        }

        Fee fee = new Fee();
        fee.setIssuerUnit(Constants.DEFAULT_ISSUER_UNIT);
        fee.setTaxCode(!TextUtils.isEmpty(taxCode) ? taxCode : Constants.DEFAULT_TAX_CODE);
        fee.setInvoiceSerial("KTX/26E");
        fee.setStudentId(studentId);
        fee.setFeeType(feeType);
        if (!TextUtils.isEmpty(building)) {
            fee.setBuilding(building);
        }
        if (!TextUtils.isEmpty(roomId)) {
            fee.setRoomId(roomId);
        }
        if (!TextUtils.isEmpty(billingPeriod)) {
            fee.setBillingPeriod(billingPeriod);
        }
        if (!TextUtils.isEmpty(periodStart)) {
            fee.setPeriodStartDate(periodStart);
        }
        if (!TextUtils.isEmpty(periodEnd)) {
            fee.setPeriodEndDate(periodEnd);
        }
        if (!TextUtils.isEmpty(billingDaysStr)) {
            try {
                int days = Integer.parseInt(billingDaysStr);
                if (days > 0) {
                    fee.setBillingDays(days);
                }
            } catch (NumberFormatException ignored) {
            }
        }
        if (fee.getBillingDays() == null) {
            fee.setBillingDays(FormatUtils.computeBillingDays(periodStart, periodEnd));
        }
        if (!TextUtils.isEmpty(title)) {
            fee.setTitle(title);
        }
        fee.setAmount(amount);
        fee.setAmountInWords(FormatUtils.formatAmountInWords(amount));

        List<FeeLineItem> items = new ArrayList<>();
        StringBuilder autoDesc = new StringBuilder();
        double computedRoomTotal = 0;

        if (electricInput != null && electricInput.hasReadings()) {
            double usage = (electricInput.newIndex - electricInput.oldIndex) * electricInput.multiplier;
            double subtotal = Math.round(usage * electricInput.unitPrice);
            double vatAmt = Math.round(subtotal * electricInput.vatRate / 100.0);
            double roomElecTotal = subtotal + vatAmt;
            computedRoomTotal += roomElecTotal;

            fee.setElectricMeterCode(electricInput.meterCode);
            fee.setElectricOldIndex(electricInput.oldIndex);
            fee.setElectricNewIndex(electricInput.newIndex);
            fee.setElectricMultiplier(electricInput.multiplier);
            fee.setElectricUnitPrice(electricInput.unitPrice);
            fee.setElectricSubtotal(subtotal);
            fee.setElectricVatRate(electricInput.vatRate);
            fee.setElectricVatAmount(vatAmt);
            fee.setElectricAmount(roomElecTotal);
            fee.setRoomShareCount(1);

            String detail = FormatUtils.formatNumber(usage) + " kWh × "
                    + FormatUtils.formatCurrency(electricInput.unitPrice) + "/kWh";
            items.add(new FeeLineItem("Tiền điện sinh hoạt", detail, subtotal));
            if (vatAmt > 0) {
                items.add(new FeeLineItem(
                        "Thuế GTGT tiền điện",
                        FormatUtils.formatNumber(electricInput.vatRate) + "%",
                        vatAmt));
            }
            autoDesc.append("Điện tiêu thụ ").append(FormatUtils.formatNumber(usage)).append(" kWh");
        }

        if (waterInput != null && waterInput.hasReadings()) {
            double usage = waterInput.newIndex - waterInput.oldIndex;
            double subtotal = Math.round(usage * waterInput.unitPrice);
            double vatAmt = Math.round((subtotal + waterInput.envFee) * waterInput.vatRate / 100.0);
            double roomWaterTotal = subtotal + waterInput.envFee + vatAmt;
            computedRoomTotal += roomWaterTotal;

            fee.setWaterMeterCode(waterInput.meterCode);
            fee.setWaterOldIndex(waterInput.oldIndex);
            fee.setWaterNewIndex(waterInput.newIndex);
            fee.setWaterUnitPrice(waterInput.unitPrice);
            fee.setWaterSubtotal(subtotal);
            fee.setWaterEnvFee(waterInput.envFee);
            fee.setWaterVatRate(waterInput.vatRate);
            fee.setWaterVatAmount(vatAmt);
            fee.setWaterAmount(roomWaterTotal);
            fee.setRoomShareCount(1);

            String detail = FormatUtils.formatNumber(usage) + " m³ × "
                    + FormatUtils.formatCurrency(waterInput.unitPrice) + "/m³";
            items.add(new FeeLineItem("Tiền nước sạch", detail, subtotal));
            if (waterInput.envFee > 0) {
                items.add(new FeeLineItem("Phí BVMT / Thoát nước thải", "Phí bảo vệ môi trường", waterInput.envFee));
            }
            if (vatAmt > 0) {
                items.add(new FeeLineItem(
                        "Thuế GTGT tiền nước",
                        FormatUtils.formatNumber(waterInput.vatRate) + "%",
                        vatAmt));
            }
            autoDesc.append("Nước tiêu thụ ").append(FormatUtils.formatNumber(usage)).append(" m³");
        }

        if (computedRoomTotal > 0) {
            fee.setRoomTotalAmount(computedRoomTotal);
        } else {
            fee.setRoomTotalAmount(amount);
        }

        if (!items.isEmpty()) {
            fee.setItems(items);
        }
        if (!TextUtils.isEmpty(description)) {
            fee.setDescription(description);
        } else if (autoDesc.length() > 0) {
            fee.setDescription(autoDesc.toString());
        }

        viewModel.createFee(fee);
    }

    @Nullable
    private MeterInput validateMeterInputs(@NonNull EditText meterCodeEt,
                                           @NonNull EditText oldEt, @NonNull TextInputLayout oldTil,
                                           @NonNull EditText newEt, @NonNull TextInputLayout newTil,
                                           @NonNull EditText priceEt, @NonNull TextInputLayout priceTil,
                                           @Nullable EditText multEt, @Nullable TextInputLayout multTil,
                                           @Nullable EditText vatEt, @Nullable TextInputLayout vatTil,
                                           @Nullable EditText envEt, @Nullable TextInputLayout envTil) {
        String meterCode = readText(meterCodeEt);
        String oldStr = readText(oldEt);
        String newStr = readText(newEt);
        String priceStr = readText(priceEt);

        if (TextUtils.isEmpty(oldStr) && TextUtils.isEmpty(newStr) && TextUtils.isEmpty(priceStr)) {
            return new MeterInput(meterCode, null, null, null, 1.0, 0.0, 0.0);
        }

        Double oldVal = parseRequiredNonNegative(oldStr, oldTil, "Nhập chỉ số cũ hợp lệ");
        Double newVal = parseRequiredNonNegative(newStr, newTil, "Nhập chỉ số mới hợp lệ");
        Double priceVal = parseRequiredPositive(priceStr, priceTil, "Nhập đơn giá > 0");
        if (oldVal == null || newVal == null || priceVal == null) {
            return null;
        }
        if (newVal < oldVal) {
            newTil.setError("Chỉ số mới phải >= chỉ số cũ");
            return null;
        }

        double multiplier = 1.0;
        if (multEt != null && multTil != null && !TextUtils.isEmpty(readText(multEt))) {
            Double parsedMult = parseRequiredPositive(readText(multEt), multTil, "Hệ số phải > 0");
            if (parsedMult == null) {
                return null;
            }
            multiplier = parsedMult;
        }

        double vatRate = 0.0;
        if (vatEt != null && vatTil != null && !TextUtils.isEmpty(readText(vatEt))) {
            Double parsedVat = parseRequiredNonNegative(readText(vatEt), vatTil, "VAT không hợp lệ");
            if (parsedVat == null) {
                return null;
            }
            vatRate = parsedVat;
        }

        double envFee = 0.0;
        if (envEt != null && envTil != null && !TextUtils.isEmpty(readText(envEt))) {
            Double parsedEnv = parseRequiredNonNegative(readText(envEt), envTil, "Phí BVMT không hợp lệ");
            if (parsedEnv == null) {
                return null;
            }
            envFee = parsedEnv;
        }

        return new MeterInput(meterCode, oldVal, newVal, priceVal, multiplier, vatRate, envFee);
    }

    @Nullable
    private Double parseRequiredNonNegative(@NonNull String raw,
                                            @NonNull TextInputLayout til,
                                            @NonNull String errorMsg) {
        try {
            double val = Double.parseDouble(raw);
            if (val < 0) {
                til.setError(errorMsg);
                return null;
            }
            return val;
        } catch (NumberFormatException ex) {
            til.setError(errorMsg);
            return null;
        }
    }

    @Nullable
    private Double parseRequiredPositive(@NonNull String raw,
                                         @NonNull TextInputLayout til,
                                         @NonNull String errorMsg) {
        try {
            double val = Double.parseDouble(raw);
            if (val <= 0) {
                til.setError(errorMsg);
                return null;
            }
            return val;
        } catch (NumberFormatException ex) {
            til.setError(errorMsg);
            return null;
        }
    }

    @Nullable
    private Double parseOptionalDouble(@NonNull EditText et) {
        String raw = readText(et);
        if (TextUtils.isEmpty(raw)) {
            return null;
        }
        try {
            return Double.parseDouble(raw);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private double nonNegativeOrDefault(@Nullable Double value, double fallback) {
        return value != null && value >= 0 ? value : fallback;
    }

    private void clearAllErrors() {
        binding.tvCreateFeeError.setVisibility(View.GONE);
        binding.tilFeeStudentId.setError(null);
        binding.tilFeeAmount.setError(null);
        binding.tilElectricOldIndex.setError(null);
        binding.tilElectricNewIndex.setError(null);
        binding.tilElectricMultiplier.setError(null);
        binding.tilElectricUnitPrice.setError(null);
        binding.tilElectricVat.setError(null);
        binding.tilWaterOldIndex.setError(null);
        binding.tilWaterNewIndex.setError(null);
        binding.tilWaterUnitPrice.setError(null);
        binding.tilWaterVat.setError(null);
        binding.tilWaterEnvFee.setError(null);
    }

    @NonNull
    private String readText(@NonNull EditText et) {
        return et.getText() != null ? et.getText().toString().trim() : "";
    }

    private void setLoading(boolean loading) {
        binding.pbCreateFee.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.tvSubmitCreateFee.setVisibility(loading ? View.INVISIBLE : View.VISIBLE);
        binding.btnSubmitCreateFee.setEnabled(!loading);
    }

    private static class MeterInput {
        @Nullable
        final String meterCode;
        @Nullable
        final Double oldIndex;
        @Nullable
        final Double newIndex;
        @Nullable
        final Double unitPrice;
        final double multiplier;
        final double vatRate;
        final double envFee;

        MeterInput(@Nullable String meterCode, @Nullable Double oldIndex,
                   @Nullable Double newIndex, @Nullable Double unitPrice,
                   double multiplier, double vatRate, double envFee) {
            this.meterCode = !TextUtils.isEmpty(meterCode) ? meterCode : null;
            this.oldIndex = oldIndex;
            this.newIndex = newIndex;
            this.unitPrice = unitPrice;
            this.multiplier = multiplier;
            this.vatRate = vatRate;
            this.envFee = envFee;
        }

        boolean hasReadings() {
            return oldIndex != null && newIndex != null && unitPrice != null;
        }
    }

    private static class SimpleAfterWatcher implements TextWatcher {
        private final Runnable callback;

        SimpleAfterWatcher(@NonNull Runnable callback) {
            this.callback = callback;
        }

        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        }

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
        }

        @Override
        public void afterTextChanged(Editable s) {
            callback.run();
        }
    }
}
