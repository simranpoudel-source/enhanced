package com.enterprise.wms.service;

import com.enterprise.wms.domain.WmsEnums.BillingType;
import com.enterprise.wms.domain.entity.BillingRecord;
import com.enterprise.wms.domain.entity.ClientEntity;
import com.enterprise.wms.dto.BillingDtos.*;
import com.enterprise.wms.repository.BillingRecordRepository;
import com.enterprise.wms.repository.ClientEntityRepository;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

@Service
public class BillingService {

    private final BillingRecordRepository billingRecordRepository;
    private final ClientEntityRepository clientEntityRepository;

    public BillingService(BillingRecordRepository billingRecordRepository,
                          ClientEntityRepository clientEntityRepository) {
        this.billingRecordRepository = billingRecordRepository;
        this.clientEntityRepository = clientEntityRepository;
    }

    // --- Client Management ---

    @Transactional
    public ClientEntity createClient(CreateClientRequest request) {
        if (clientEntityRepository.findByClientCode(request.clientCode()).isPresent()) {
            throw new IllegalArgumentException("Client code already exists: " + request.clientCode());
        }
        ClientEntity client = new ClientEntity();
        client.setClientCode(request.clientCode());
        client.setClientName(request.clientName());
        client.setContactEmail(request.contactEmail());
        client.setBillingTariffJson(request.billingTariffJson());
        return clientEntityRepository.save(client);
    }

    public List<ClientEntity> listClients() {
        return clientEntityRepository.findAll();
    }

    public ClientEntity getClient(String clientCode) {
        return clientEntityRepository.findByClientCode(clientCode)
                .orElseThrow(() -> new IllegalArgumentException("Client not found: " + clientCode));
    }

    // --- Billing Record Generation ---

    @Transactional
    public BillingRecord recordStorageFee(String clientCode, int palletCount, BigDecimal ratePerPallet,
                                          LocalDate periodStart, LocalDate periodEnd) {
        ClientEntity client = getClient(clientCode);
        BillingRecord record = new BillingRecord();
        record.setClient(client);
        record.setBillingType(BillingType.STORAGE);
        record.setDescription("Storage fee: " + palletCount + " pallets @ $" + ratePerPallet + "/pallet/month");
        record.setQuantity(palletCount);
        record.setUnitRate(ratePerPallet);
        record.setTotalAmount(ratePerPallet.multiply(BigDecimal.valueOf(palletCount)));
        record.setBillingPeriodStart(periodStart);
        record.setBillingPeriodEnd(periodEnd);
        return billingRecordRepository.save(record);
    }

    @Transactional
    public BillingRecord recordReceivingFee(String clientCode, int palletCount, BigDecimal ratePerPallet,
                                            Long referenceId) {
        ClientEntity client = getClient(clientCode);
        BillingRecord record = new BillingRecord();
        record.setClient(client);
        record.setBillingType(BillingType.INBOUND_RECEIVING);
        record.setDescription("Inbound receiving: " + palletCount + " pallets");
        record.setQuantity(palletCount);
        record.setUnitRate(ratePerPallet);
        record.setTotalAmount(ratePerPallet.multiply(BigDecimal.valueOf(palletCount)));
        record.setReferenceId(referenceId);
        record.setReferenceType("GRN");
        return billingRecordRepository.save(record);
    }

    @Transactional
    public BillingRecord recordPickPackFee(String clientCode, int orderCount, int extraItemCount,
                                           BigDecimal baseOrderRate, BigDecimal extraItemRate,
                                           Long orderId) {
        ClientEntity client = getClient(clientCode);
        BigDecimal total = baseOrderRate.multiply(BigDecimal.valueOf(orderCount))
                .add(extraItemRate.multiply(BigDecimal.valueOf(extraItemCount)));
        BillingRecord record = new BillingRecord();
        record.setClient(client);
        record.setBillingType(BillingType.PICK_PACK);
        record.setDescription("Pick/pack: " + orderCount + " orders, " + extraItemCount + " extra items");
        record.setQuantity(orderCount + extraItemCount);
        record.setUnitRate(baseOrderRate);
        record.setTotalAmount(total);
        record.setReferenceId(orderId);
        record.setReferenceType("SALES_ORDER");
        return billingRecordRepository.save(record);
    }

    @Transactional
    public BillingRecord recordAccessorialCharge(String clientCode, String description,
                                                  int quantity, BigDecimal unitRate) {
        ClientEntity client = getClient(clientCode);
        BillingRecord record = new BillingRecord();
        record.setClient(client);
        record.setBillingType(BillingType.ACCESSORIAL);
        record.setDescription(description);
        record.setQuantity(quantity);
        record.setUnitRate(unitRate);
        record.setTotalAmount(unitRate.multiply(BigDecimal.valueOf(quantity)));
        return billingRecordRepository.save(record);
    }

    // --- Billing Summary ---

    public BillingSummaryResponse generateBillingSummary(String clientCode, LocalDate periodStart, LocalDate periodEnd) {
        ClientEntity client = getClient(clientCode);
        List<BillingRecord> records = billingRecordRepository
                .findByClientAndBillingPeriodStartGreaterThanEqualAndBillingPeriodEndLessThanEqual(
                        client, periodStart, periodEnd);

        // If no period-specific records, get all uninvoiced
        if (records.isEmpty()) {
            records = billingRecordRepository.findByClientAndIsInvoicedFalse(client);
        }

        BigDecimal storageFees = sumByType(records, BillingType.STORAGE);
        BigDecimal receivingFees = sumByType(records, BillingType.INBOUND_RECEIVING);
        BigDecimal pickPackFees = sumByType(records, BillingType.PICK_PACK);
        BigDecimal accessorialFees = sumByType(records, BillingType.ACCESSORIAL)
                .add(sumByType(records, BillingType.PALLET_OUT))
                .add(sumByType(records, BillingType.LONG_TERM_STORAGE));
        BigDecimal grandTotal = storageFees.add(receivingFees).add(pickPackFees).add(accessorialFees);

        List<BillingRecordResponse> lineItems = records.stream()
                .map(r -> new BillingRecordResponse(
                        r.getId(),
                        client.getClientCode(),
                        r.getBillingType().name(),
                        r.getDescription(),
                        r.getQuantity(),
                        r.getUnitRate(),
                        r.getTotalAmount(),
                        r.getIsInvoiced(),
                        r.getCreatedAt().toString()
                ))
                .toList();

        return new BillingSummaryResponse(
                client.getClientCode(),
                client.getClientName(),
                periodStart.toString(),
                periodEnd.toString(),
                storageFees,
                receivingFees,
                pickPackFees,
                accessorialFees,
                grandTotal,
                lineItems
        );
    }

    public Page<BillingRecord> getBillingHistory(String clientCode, Pageable pageable) {
        ClientEntity client = getClient(clientCode);
        return billingRecordRepository.findByClient(client, pageable);
    }

    @Transactional
    public int markAsInvoiced(String clientCode, LocalDate periodStart, LocalDate periodEnd) {
        ClientEntity client = getClient(clientCode);
        List<BillingRecord> records = billingRecordRepository
                .findByClientAndBillingPeriodStartGreaterThanEqualAndBillingPeriodEndLessThanEqual(
                        client, periodStart, periodEnd);
        if (records.isEmpty()) {
            records = billingRecordRepository.findByClientAndIsInvoicedFalse(client);
        }
        int count = 0;
        for (BillingRecord record : records) {
            if (!record.getIsInvoiced()) {
                record.setIsInvoiced(true);
                billingRecordRepository.save(record);
                count++;
            }
        }
        return count;
    }

    private BigDecimal sumByType(List<BillingRecord> records, BillingType type) {
        return records.stream()
                .filter(r -> r.getBillingType() == type)
                .map(BillingRecord::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(4, RoundingMode.HALF_UP);
    }
}
