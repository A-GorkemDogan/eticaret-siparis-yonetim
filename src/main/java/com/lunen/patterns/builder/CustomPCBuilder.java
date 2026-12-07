package com.lunen.patterns.builder;

import com.lunen.model.ProductVariant;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Builder Tasarım Deseni:
 * 6 zorunlu bileşenle özel PC konfigürasyonunu adım adım kurar ve doğrular.
 */
public class CustomPCBuilder {

    public static final String PART_CPU = "CPU";
    public static final String PART_GPU = "GPU";
    public static final String PART_MOTHERBOARD = "MOTHERBOARD";
    public static final String PART_RAM = "RAM";
    public static final String PART_SSD = "SSD";
    public static final String PART_CASE_PSU = "CASE_PSU";

    public static final List<String> REQUIRED_PARTS = List.of(
            PART_CPU, PART_GPU, PART_MOTHERBOARD, PART_RAM, PART_SSD, PART_CASE_PSU
    );

    private String bundleName = "Özel PC";
    private ProductVariant cpu;
    private ProductVariant gpu;
    private ProductVariant motherboard;
    private ProductVariant ram;
    private int ramQuantity = 1;
    private ProductVariant ssd;
    private int ssdQuantity = 1;
    private ProductVariant casePsu;

    public CustomPCBuilder setBundleName(String bundleName) {
        if (bundleName != null && !bundleName.isBlank()) {
            this.bundleName = bundleName.trim();
        }
        return this;
    }

    public CustomPCBuilder setCpu(ProductVariant cpu) {
        this.cpu = cpu;
        return this;
    }

    public CustomPCBuilder setGpu(ProductVariant gpu) {
        this.gpu = gpu;
        return this;
    }

    public CustomPCBuilder setMotherboard(ProductVariant motherboard) {
        this.motherboard = motherboard;
        return this;
    }

    public CustomPCBuilder setRam(ProductVariant ram, int quantity) {
        this.ram = ram;
        this.ramQuantity = Math.max(1, quantity);
        return this;
    }

    public CustomPCBuilder setSsd(ProductVariant ssd, int quantity) {
        this.ssd = ssd;
        this.ssdQuantity = Math.max(1, quantity);
        return this;
    }

    public CustomPCBuilder setCasePsu(ProductVariant casePsu) {
        this.casePsu = casePsu;
        return this;
    }

    public ProductVariant getCpu() { return cpu; }
    public ProductVariant getGpu() { return gpu; }
    public ProductVariant getMotherboard() { return motherboard; }
    public ProductVariant getRam() { return ram; }
    public int getRamQuantity() { return ramQuantity; }
    public ProductVariant getSsd() { return ssd; }
    public int getSsdQuantity() { return ssdQuantity; }
    public ProductVariant getCasePsu() { return casePsu; }

    public int getSelectedCategoryCount() {
        int count = 0;
        if (cpu != null) count++;
        if (gpu != null) count++;
        if (motherboard != null) count++;
        if (ram != null) count++;
        if (ssd != null) count++;
        if (casePsu != null) count++;
        return count;
    }

    public boolean isComplete() {
        return getSelectedCategoryCount() == REQUIRED_PARTS.size();
    }

    public List<String> getMissingPartLabels() {
        List<String> missing = new ArrayList<>();
        if (cpu == null) missing.add("İşlemci (CPU)");
        if (gpu == null) missing.add("Ekran Kartı (GPU)");
        if (motherboard == null) missing.add("Anakart");
        if (ram == null) missing.add("RAM");
        if (ssd == null) missing.add("SSD");
        if (casePsu == null) missing.add("Kasa & PSU");
        return missing;
    }

    public double calculateCurrentTotal() {
        double total = 0.0;
        if (cpu != null) total += cpu.getPrice();
        if (gpu != null) total += gpu.getPrice();
        if (motherboard != null) total += motherboard.getPrice();
        if (ram != null) total += ram.getPrice() * ramQuantity;
        if (ssd != null) total += ssd.getPrice() * ssdQuantity;
        if (casePsu != null) total += casePsu.getPrice();
        return total;
    }

    public CustomPCBuild build() {
        List<String> missing = getMissingPartLabels();
        if (!missing.isEmpty()) {
            throw new IllegalStateException("Eksik bileşenler var: " + String.join(", ", missing));
        }

        validateStock("İşlemci", cpu, 1);
        validateStock("Ekran Kartı", gpu, 1);
        validateStock("Anakart", motherboard, 1);
        validateStock("RAM", ram, ramQuantity);
        validateStock("SSD", ssd, ssdQuantity);
        validateStock("Kasa & PSU", casePsu, 1);

        Map<String, SelectedPart> parts = new LinkedHashMap<>();
        parts.put(PART_CPU, new SelectedPart(PART_CPU, cpu, 1));
        parts.put(PART_GPU, new SelectedPart(PART_GPU, gpu, 1));
        parts.put(PART_MOTHERBOARD, new SelectedPart(PART_MOTHERBOARD, motherboard, 1));
        parts.put(PART_RAM, new SelectedPart(PART_RAM, ram, ramQuantity));
        parts.put(PART_SSD, new SelectedPart(PART_SSD, ssd, ssdQuantity));
        parts.put(PART_CASE_PSU, new SelectedPart(PART_CASE_PSU, casePsu, 1));

        return new CustomPCBuild(bundleName, parts, calculateCurrentTotal());
    }

    private void validateStock(String label, ProductVariant variant, int requestedQty) {
        if (!variant.isActive() || variant.getStock() < requestedQty) {
            throw new IllegalStateException(
                    label + " için yeterli stok yok (İstenen: " + requestedQty + ", Mevcut: " + variant.getStock() + ")."
            );
        }
    }

    public static final class SelectedPart {
        private final String partType;
        private final ProductVariant variant;
        private final int quantity;

        public SelectedPart(String partType, ProductVariant variant, int quantity) {
            this.partType = partType;
            this.variant = variant;
            this.quantity = quantity;
        }

        public String getPartType() { return partType; }
        public ProductVariant getVariant() { return variant; }
        public int getQuantity() { return quantity; }
        public double getLineTotal() { return variant.getPrice() * quantity; }
    }

    public static final class CustomPCBuild {
        private final String bundleName;
        private final Map<String, SelectedPart> parts;
        private final double totalPrice;

        public CustomPCBuild(String bundleName, Map<String, SelectedPart> parts, double totalPrice) {
            this.bundleName = bundleName;
            this.parts = Collections.unmodifiableMap(new LinkedHashMap<>(parts));
            this.totalPrice = totalPrice;
        }

        public String getBundleName() { return bundleName; }
        public Map<String, SelectedPart> getParts() { return parts; }
        public List<SelectedPart> getPartList() { return new ArrayList<>(parts.values()); }
        public double getTotalPrice() { return totalPrice; }
    }
}