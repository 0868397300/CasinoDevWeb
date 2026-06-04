package sopvn.demo.payment.controller;

import org.springframework.data.domain.Sort;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import sopvn.demo.payment.entity.DepositPackageEntity;
import sopvn.demo.payment.repository.DepositPackageRepository;
import sopvn.demo.payment.repository.DepositOrderRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Controller
@RequestMapping("/admin/payments/packages")
public class AdminDepositPackageController {

    @Autowired
    private DepositPackageRepository depositPackageRepository;

    @Autowired
    private DepositOrderRepository depositOrderRepository;

    @GetMapping
    public String viewPackages(Model model) {
        List<DepositPackageEntity> packages = depositPackageRepository.findAll(Sort.by(Sort.Direction.DESC, "id"));
        model.addAttribute("packages", packages);
        model.addAttribute("activeModule", "PAYMENT");
        model.addAttribute("activeTab", "PAYMENT_PACKAGES");
        return "admin/payment/admin-deposit-packages";
    }

    @PostMapping("/create")
    public String createPackage(@RequestParam String code,
                                @RequestParam String name,
                                @RequestParam BigDecimal priceAmount,
                                @RequestParam Long chipAmount,
                                @RequestParam(defaultValue = "0") Long bonusChip,
                                @RequestParam(defaultValue = "false") Boolean isActive,
                                RedirectAttributes ra) {
        try {
            code = code.trim().toUpperCase();
            name = name.trim();

            if (code.isEmpty() || name.isEmpty() || priceAmount == null || chipAmount == null) {
                throw new IllegalArgumentException("Required fields cannot be empty!");
            }

            DepositPackageEntity pkg = new DepositPackageEntity();
            pkg.setCode(code);
            pkg.setName(name);
            pkg.setPriceAmount(priceAmount);
            pkg.setChipAmount(chipAmount);
            pkg.setBonusChip(bonusChip);
            pkg.setIsActive(isActive);
            pkg.setCreatedAt(LocalDateTime.now());

            depositPackageRepository.save(pkg);
            ra.addFlashAttribute("successMessage", "Deposit package '" + name + "' created successfully!");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Error: " + e.getMessage());
        }
        return "redirect:/admin/payments/packages";
    }

    @PostMapping("/{id}/update")
    public String updatePackage(@PathVariable Long id,
                                @RequestParam String name,
                                @RequestParam BigDecimal priceAmount,
                                @RequestParam Long chipAmount,
                                @RequestParam(defaultValue = "0") Long bonusChip,
                                RedirectAttributes ra) {
        try {
            DepositPackageEntity pkg = depositPackageRepository.findById(id)
                    .orElseThrow(() -> new IllegalArgumentException("Deposit package #" + id + " not found."));

            pkg.setName(name.trim());
            pkg.setPriceAmount(priceAmount);
            pkg.setChipAmount(chipAmount);
            pkg.setBonusChip(bonusChip);

            depositPackageRepository.save(pkg);
            ra.addFlashAttribute("successMessage", "Deposit package updated successfully!");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Error: " + e.getMessage());
        }
        return "redirect:/admin/payments/packages";
    }

    @PostMapping("/{id}/toggle")
    public String togglePackage(@PathVariable Long id, RedirectAttributes ra) {
        try {
            DepositPackageEntity pkg = depositPackageRepository.findById(id)
                    .orElseThrow(() -> new IllegalArgumentException("Deposit package #" + id + " not found."));

            pkg.setIsActive(!pkg.getIsActive());
            depositPackageRepository.save(pkg);
            ra.addFlashAttribute("successMessage", "Toggled status for package '" + pkg.getName() + "' successfully.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Error: " + e.getMessage());
        }
        return "redirect:/admin/payments/packages";
    }

    @PostMapping("/{id}/delete")
    public String deletePackage(@PathVariable Long id, RedirectAttributes ra) {
        try {
            DepositPackageEntity pkg = depositPackageRepository.findById(id)
                    .orElseThrow(() -> new IllegalArgumentException("Deposit package #" + id + " not found."));
            
            if (depositOrderRepository.existsByDepositPackage_Id(id)) {
                if (pkg.getIsActive()) {
                    pkg.setIsActive(false);
                    depositPackageRepository.save(pkg);
                    ra.addFlashAttribute("successMessage", "Cannot hard-delete (transactions exist). Package '" + pkg.getName() + "' has been automatically deactivated instead!");
                } else {
                    ra.addFlashAttribute("errorMessage", "Cannot delete this deposit package (linked transactions exist and it is already inactive)!");
                }
            } else {
                depositPackageRepository.delete(pkg);
                ra.addFlashAttribute("successMessage", "Deposit package deleted successfully!");
            }
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/payments/packages";
    }
}
