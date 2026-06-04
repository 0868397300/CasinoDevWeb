package sopvn.demo.payment.controller;

import org.springframework.data.domain.Sort;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import sopvn.demo.payment.entity.WithdrawChannelEntity;
import sopvn.demo.payment.repository.WithdrawChannelRepository;

import java.util.List;

@Controller
@RequestMapping("/admin/payments/withdraw-channels")
public class AdminWithdrawChannelController {

    @Autowired
    private WithdrawChannelRepository withdrawChannelRepository;

    @GetMapping
    public String viewWithdrawChannels(Model model) {
        List<WithdrawChannelEntity> channels = withdrawChannelRepository.findAll(Sort.by(Sort.Direction.DESC, "id"));
        model.addAttribute("channels", channels);
        model.addAttribute("activeModule", "PAYMENT");
        model.addAttribute("activeTab", "PAYMENT_WITHDRAW_CHANNELS");
        return "admin/payment/admin-withdraw-channels";
    }

    @PostMapping("/create")
    public String createChannel(@RequestParam String code,
                                @RequestParam String name,
                                @RequestParam(defaultValue = "false") Boolean isActive,
                                RedirectAttributes ra) {
        try {
            code = code.trim().toUpperCase();
            name = name.trim();

            if (code.isEmpty() || name.isEmpty()) {
                throw new IllegalArgumentException("Channel code and name cannot be empty!");
            }

            WithdrawChannelEntity channel = new WithdrawChannelEntity();
            channel.setCode(code);
            channel.setName(name);
            channel.setIsActive(isActive);

            withdrawChannelRepository.save(channel);
            ra.addFlashAttribute("successMessage", "Withdrawal channel '" + name + "' created successfully!");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Error: " + e.getMessage());
        }
        return "redirect:/admin/payments/withdraw-channels";
    }

    @PostMapping("/{id}/update")
    public String updateChannel(@PathVariable Long id,
                                @RequestParam String name,
                                RedirectAttributes ra) {
        try {
            WithdrawChannelEntity channel = withdrawChannelRepository.findById(id)
                    .orElseThrow(() -> new IllegalArgumentException("Withdrawal channel #" + id + " not found."));

            channel.setName(name.trim());
            withdrawChannelRepository.save(channel);
            ra.addFlashAttribute("successMessage", "Withdrawal channel name updated successfully!");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Error: " + e.getMessage());
        }
        return "redirect:/admin/payments/withdraw-channels";
    }

    @PostMapping("/{id}/toggle")
    public String toggleChannel(@PathVariable Long id, RedirectAttributes ra) {
        try {
            WithdrawChannelEntity channel = withdrawChannelRepository.findById(id)
                    .orElseThrow(() -> new IllegalArgumentException("Withdrawal channel #" + id + " not found."));

            channel.setIsActive(!channel.getIsActive());
            withdrawChannelRepository.save(channel);
            ra.addFlashAttribute("successMessage", "Toggled status for channel '" + channel.getName() + "' successfully.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Error: " + e.getMessage());
        }
        return "redirect:/admin/payments/withdraw-channels";
    }
}
