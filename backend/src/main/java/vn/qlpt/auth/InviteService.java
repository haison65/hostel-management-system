package vn.qlpt.auth;

import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.qlpt.contract.TenantService;
import vn.qlpt.contract.TenantService.Profile;
import vn.qlpt.shared.error.AppException;
import vn.qlpt.shared.error.ErrorCode;

/** An owner gives a tenant access to their invoices (FR-AUTH-03). */
@Service
class InviteService {

  private final TenantService tenants;
  private final UserRepository users;
  private final AccountService accounts;
  private final OneTimeTokenService oneTimeTokens;

  InviteService(
      TenantService tenants,
      UserRepository users,
      AccountService accounts,
      OneTimeTokenService oneTimeTokens) {
    this.tenants = tenants;
    this.users = users;
    this.accounts = accounts;
    this.oneTimeTokens = oneTimeTokens;
  }

  @Transactional
  void invite(UUID ownerId, UUID tenantId) {
    String email = Emails.normalize(tenants.lockForOwner(tenantId, ownerId).email());
    if (email == null || email.isEmpty()) {
      throw new AppException(ErrorCode.VALIDATION_ERROR, "Hồ sơ này chưa có email");
    }
    rejectOwner(users.findByEmail(email));
    oneTimeTokens.sendInvite(tenantId, email);
  }

  /**
   * Links the invited profile to the account with the invited email.
   *
   * @param password for a new account, or null
   * @param userId the logged-in user, or null
   */
  @Transactional
  User accept(String token, String password, UUID userId) {
    Profile profile = tenants.lock(oneTimeTokens.tenantOf(token));
    OneTimeToken invite = oneTimeTokens.consume(token, OneTimeToken.Purpose.TENANT_INVITE);
    String email = oneTimeTokens.recipientOf(invite);
    if (!email.equals(Emails.normalize(profile.email()))) {
      // The owner corrected the address. Whoever got the old email is not the tenant.
      throw OneTimeTokenService.invalid();
    }
    Optional<User> account = users.findByEmail(email);
    rejectOwner(account);
    User user =
        userId == null
            ? createAccount(account, email, password, profile.fullName())
            : account
                .filter(u -> u.getId().equals(userId))
                .orElseThrow(() ->
                    new AppException(
                        ErrorCode.TOKEN_INVALID,
                        "Lời mời này gửi cho một email khác với tài khoản đang đăng nhập"));
    tenants.linkAccount(profile.id(), user.getId());
    return user;
  }

  private User createAccount(
      Optional<User> existing, String email, String password, String fullName) {
    if (existing.isPresent()) {
      throw new AppException(
          ErrorCode.EMAIL_TAKEN,
          "Email này đã có tài khoản người thuê. Đăng nhập để thêm hồ sơ vào tài khoản đó");
    }
    if (password == null) {
      throw new AppException(ErrorCode.VALIDATION_ERROR, "Hãy đặt mật khẩu để tạo tài khoản");
    }
    return accounts.create(Role.TENANT, email, password, fullName);
  }

  private static void rejectOwner(Optional<User> account) {
    if (account.filter(u -> u.getRole() == Role.OWNER).isPresent()) {
      throw new AppException(
          ErrorCode.EMAIL_TAKEN,
          "Email này thuộc một tài khoản chủ trọ. Hồ sơ người thuê cần một email khác");
    }
  }
}
