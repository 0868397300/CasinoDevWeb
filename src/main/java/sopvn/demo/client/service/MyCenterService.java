package sopvn.demo.client.service;

import org.springframework.stereotype.Service;
import sopvn.demo.auth.repository.AccountRepository;
import sopvn.demo.client.repository.MyCenterRepository;
import sopvn.demo.client.viewmodel.MyCenterVm;
import sopvn.demo.core.service.WalletService;
import sopvn.demo.core.web.ClientIpResolver;
import sopvn.demo.promo.repository.VipRepository;

@Service
public class MyCenterService {

    private final AccountRepository accountRepository;
    private final WalletService walletService;
    private final VipRepository vipRepository;
    private final MyCenterRepository myCenterRepository;

    public MyCenterService(AccountRepository accountRepository,
                           WalletService walletService,
                           VipRepository vipRepository,
                           MyCenterRepository myCenterRepository) {
        this.accountRepository = accountRepository;
        this.walletService = walletService;
        this.vipRepository = vipRepository;
        this.myCenterRepository = myCenterRepository;
    }

    public MyCenterVm build(long userId) {
        MyCenterVm vm = new MyCenterVm();
        vm.username = accountRepository.getUsername(userId);
        vm.vipName = vipRepository.getVipTierName(userId);
        vm.vipPoints = vipRepository.getVipPoints(userId);

        long wid = walletService.ensureWallet(userId);
        WalletService.WalletBalanceBreakdown balance = walletService.getBalanceBreakdown(wid);
        vm.availableBalance = balance.availableBalance();
        vm.heldBalance = balance.heldBalance();
        vm.totalBalance = balance.totalBalance();
        vm.chipBalance = vm.availableBalance;

        vm.createdAt = myCenterRepository.getCreatedAt(userId);
        vm.lastLoginAt = myCenterRepository.getLastLoginAt(userId);
        vm.lastLoginIp = ClientIpResolver.normalize(myCenterRepository.getLastLoginIp(userId));

        vm.pendingDepositCount = myCenterRepository.countPendingDeposits(userId);
        vm.pendingWithdrawCount = myCenterRepository.countPendingWithdraws(userId);
        return vm;
    }
}