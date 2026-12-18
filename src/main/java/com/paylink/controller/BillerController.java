package com.paylink.controller;

import com.paylink.entity.Biller;
import com.paylink.entity.BillerService;
import com.paylink.service.BillerAdapterFactory;
import com.paylink.service.BillerCatalogService;
import com.paylink.service.FeeCalculator;
import java.math.BigDecimal;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/billers")
public class BillerController {

    private final BillerCatalogService catalogService;
    private final BillerAdapterFactory adapterFactory;
    private final FeeCalculator feeCalculator;

    public BillerController(BillerCatalogService catalogService,
                            BillerAdapterFactory adapterFactory,
                            FeeCalculator feeCalculator) {
        this.catalogService = catalogService;
        this.adapterFactory = adapterFactory;
        this.feeCalculator = feeCalculator;
    }

    @GetMapping
    public List<Biller> list() {
        return catalogService.listBillers();
    }

    @PostMapping
    public Biller add(@RequestBody Map<String, Object> body) {
        return catalogService.addBiller(
                (String) body.get("code"),
                (String) body.get("name"),
                (String) body.get("adapterType"),
                (String) body.get("baseUrl"),
                (String) body.getOrDefault("performedBy", "ADMIN"));
    }

    @PutMapping("/{id}")
    public Biller update(@PathVariable Long id,
                         @RequestBody Map<String, Object> body) {
        return catalogService.updateBiller(
                id,
                (String) body.get("name"),
                (String) body.get("adapterType"),
                (String) body.get("baseUrl"),
                (String) body.getOrDefault("status", "ACTIVE"),
                (String) body.getOrDefault("performedBy", "ADMIN"));
    }

    @GetMapping("/{code}/services")
    public List<BillerService> services(@PathVariable String code) {
        return catalogService.listServices(code);
    }

    @PostMapping("/{code}/services")
    public BillerService addService(@PathVariable String code,
                                    @RequestBody Map<String, Object> body) {
        return catalogService.addService(
                code,
                (String) body.get("code"),
                (String) body.get("name"),
                (String) body.get("requiredFields"),
                (String) body.getOrDefault("performedBy", "ADMIN"));
    }

    @PutMapping("/services/{serviceId}")
    public BillerService updateService(
            @PathVariable Long serviceId,
            @RequestBody Map<String, Object> body) {
        return catalogService.updateService(
                serviceId,
                (String) body.get("name"),
                (String) body.get("requiredFields"),
                (String) body.getOrDefault("status", "ACTIVE"),
                (String) body.getOrDefault("performedBy", "ADMIN"));
    }

    @PostMapping("/{code}/inquire")
    public Map<String, Object> inquire(
            @PathVariable String code,
            @RequestBody Map<String, Object> body) {
        String reference = (String) body.get("billReference");
        Map<String, Object> response = new HashMap<>(
                adapterFactory.getAdapter(code).inquire(reference, body));
        BigDecimal amount = new BigDecimal(
                response.get("amount").toString());
        BigDecimal fee = feeCalculator.calculateFee(code, amount);
        response.put("amount", amount);
        response.put("fee", fee);
        response.put("totalAmount", amount.add(fee));
        return response;
    }
}
