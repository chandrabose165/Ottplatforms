package backend.demo.service;

import backend.demo.config.DataSeeder;
import backend.demo.config.JwtAuthenticationFilter;
import backend.demo.config.JwtService;
import backend.demo.dto.AuthDtos.*;
import backend.demo.dto.CatalogDtos.CreateProfileRequest;
import backend.demo.dto.CatalogDtos.UpdatePreferencesRequest;
import backend.demo.dto.DtoMapper;
import backend.demo.dto.FeatureDtos.*;
import backend.demo.dto.SubscriptionDtos.ActiveSubscriptionResponse;
import backend.demo.entity.*;
import backend.demo.exception.ApiException;
import backend.demo.repository.*;
import java.security.SecureRandom;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserAccountRepository userRepo;
    private final UserProfileRepository profileRepo;
    private final UserFavoriteRepository favoriteRepo;
    private final UserSubscriptionRepository subscriptionRepo;
    private final SubscriptionPlanRepository planRepo;
    private final PlatformSettingsRepository settingsRepo;
    private final ActivityLogRepository activityRepo;
    private final ProfileWatchRecordRepository watchRepo;
    private final PasswordResetTokenRepository resetTokenRepo;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final DataSeeder dataSeeder;
    private final PaymentService paymentService;
    private final SecureRandom random = new SecureRandom();

    public AuthService(
            UserAccountRepository userRepo,
            UserProfileRepository profileRepo,
            UserFavoriteRepository favoriteRepo,
            UserSubscriptionRepository subscriptionRepo,
            SubscriptionPlanRepository planRepo,
            PlatformSettingsRepository settingsRepo,
            ActivityLogRepository activityRepo,
            ProfileWatchRecordRepository watchRepo,
            PasswordResetTokenRepository resetTokenRepo,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            DataSeeder dataSeeder,
            PaymentService paymentService) {
        this.userRepo = userRepo;
        this.profileRepo = profileRepo;
        this.favoriteRepo = favoriteRepo;
        this.subscriptionRepo = subscriptionRepo;
        this.planRepo = planRepo;
        this.settingsRepo = settingsRepo;
        this.activityRepo = activityRepo;
        this.watchRepo = watchRepo;
        this.resetTokenRepo = resetTokenRepo;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.dataSeeder = dataSeeder;
        this.paymentService = paymentService;
    }

    public AuthResponse login(LoginRequest request) {
        UserAccount user = userRepo.findByEmailIgnoreCase(request.email().trim())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }

        if (!"Active".equalsIgnoreCase(user.getStatus())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Your account has been suspended");
        }

        boolean remember = Boolean.TRUE.equals(request.remember());
        String token = jwtService.generateToken(user.getId(), user.getEmail(), user.getRole(), remember);
        return buildAuthResponse(user, token);
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        PlatformSettings settings = settingsRepo.findById(1L).orElse(null);
        if (settings != null && !settings.isRegistrationsOpen()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "New registrations are currently closed");
        }

        if (request.confirm() != null && !request.password().equals(request.confirm())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Passwords do not match");
        }

        if (Boolean.FALSE.equals(request.agreed())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Please accept the terms");
        }

        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepo.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists");
        }

        UserAccount user = new UserAccount();
        user.setName(request.name().trim());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setPlan("FREE");
        user.setStatus("Active");
        user.setRole("USER");
        user = userRepo.save(user);

        dataSeeder.createDefaultProfiles(user.getId());
        dataSeeder.createDefaultNotifications(user.getId());

        ActivityLog log = new ActivityLog();
        log.setIcon("user");
        log.setLabel("New User Registered");
        log.setSub(user.getEmail());
        log.setTimeLabel("Just now");
        log.setColor("text-green-400");
        activityRepo.save(log);

        String token = jwtService.generateToken(user.getId(), user.getEmail(), user.getRole(), false);
        return buildAuthResponse(user, token);
    }

    @Transactional
    public ForgotPasswordResponse requestPasswordReset(ForgotPasswordRequest request) {
        String email = request.email().trim().toLowerCase();
        UserAccount user = userRepo.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No account found with this email"));

        String code = String.format("%06d", random.nextInt(1_000_000));
        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setEmail(user.getEmail());
        resetToken.setResetCode(code);
        resetToken.setExpiresAt(System.currentTimeMillis() + 15 * 60 * 1000L);
        resetToken.setUsed(false);
        resetTokenRepo.save(resetToken);

        return new ForgotPasswordResponse(
                "Password reset code generated for your account.",
                user.getEmail(),
                code);
    }

    @Transactional
    public Map<String, String> resetPassword(ResetPasswordRequest request) {
        String email = request.email().trim().toLowerCase();
        PasswordResetToken token = resetTokenRepo.findTopByEmailIgnoreCaseAndUsedFalseOrderByIdDesc(email)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "No active reset request found"));

        if (token.getExpiresAt() < System.currentTimeMillis()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Reset code has expired");
        }
        if (!token.getResetCode().equals(request.resetCode().trim())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid reset code");
        }

        UserAccount user = userRepo.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Account not found"));
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepo.save(user);

        token.setUsed(true);
        resetTokenRepo.save(token);

        return Map.of("message", "Password updated successfully");
    }

    @Transactional
    public AuthResponse oauthLogin(OAuthLoginRequest request) {
        String provider = request.provider().trim();
        String providerSlug = provider.toLowerCase().replaceAll("[^a-z0-9]", "");
        if (!"google".equals(providerSlug) && !"github".equals(providerSlug)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported social provider: " + provider);
        }

        String email = (request.email() != null && !request.email().isBlank())
                ? request.email().trim().toLowerCase()
                : providerSlug + ".user@cineflick.com";

        UserAccount user = userRepo.findByEmailIgnoreCase(email).orElseGet(() -> {
            PlatformSettings settings = settingsRepo.findById(1L).orElse(null);
            if (settings != null && !settings.isRegistrationsOpen()) {
                throw new ApiException(HttpStatus.FORBIDDEN, "New registrations are currently closed");
            }
            String displayName = (request.name() != null && !request.name().isBlank())
                    ? request.name().trim()
                    : ("google".equals(providerSlug) ? "Google Viewer" : "GitHub Viewer");
            UserAccount created = new UserAccount();
            created.setName(displayName);
            created.setEmail(email);
            created.setPasswordHash(passwordEncoder.encode("oauth-" + System.currentTimeMillis()));
            created.setPlan("FREE");
            created.setStatus("Active");
            created.setRole("USER");
            created = userRepo.save(created);
            dataSeeder.createDefaultProfiles(created.getId());
            dataSeeder.createDefaultNotifications(created.getId());
            return created;
        });

        if (!"Active".equalsIgnoreCase(user.getStatus())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Your account has been suspended");
        }

        String jwt = jwtService.generateToken(user.getId(), user.getEmail(), user.getRole(), true);
        return buildAuthResponse(user, jwt);
    }

    public AuthResponse getCurrentSession(Long userId) {
        UserAccount user = getUserOrThrow(userId);
        return buildAuthResponse(user, null);
    }

    public void logout(String authorizationHeader) {
        String token = JwtAuthenticationFilter.extractBearerToken(authorizationHeader);
        if (token != null) {
            jwtService.revokeToken(token);
        }
    }

    @Transactional
    public AuthResponse refreshSession(Long userId, String authorizationHeader) {
        UserAccount user = getUserOrThrow(userId);
        if (!"Active".equalsIgnoreCase(user.getStatus())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Your account has been suspended");
        }
        String currentToken = JwtAuthenticationFilter.extractBearerToken(authorizationHeader);
        boolean remember = currentToken != null && jwtService.parseVerifiedClaims(currentToken)
                .map(c -> Boolean.TRUE.equals(c.get("remember", Boolean.class)))
                .orElse(false);
        if (currentToken != null) {
            jwtService.revokeToken(currentToken);
        }
        String freshToken = jwtService.generateToken(user.getId(), user.getEmail(), user.getRole(), remember);
        return buildAuthResponse(user, freshToken);
    }

    public List<ProfileResponse> getProfiles(Long userId) {
        getUserOrThrow(userId);
        return profileRepo.findByUserIdOrderByDefaultProfileDescDbIdAsc(userId).stream()
                .map(DtoMapper::toProfileResponse)
                .toList();
    }

    @Transactional
    public ProfileResponse createProfile(Long userId, CreateProfileRequest request) {
        getUserOrThrow(userId);
        String label = request.resolvedLabel();
        if (label.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Enter a nickname for this profile.");
        }
        if (label.length() > 24) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Nickname must be at most 24 characters.");
        }

        String avatar = (request.avatar() != null && !request.avatar().trim().isEmpty())
                ? request.avatar().trim()
                : "🦊";

        UserProfile profile = new UserProfile();
        profile.setUserId(userId);
        profile.setProfileId("custom-" + System.currentTimeMillis());
        profile.setLabel(label);
        profile.setDescription("Your personal profile");
        profile.setAvatar(avatar);
        profile.setAccent("from-red-500/30 to-orange-500/20");
        profile.setDefaultProfile(false);
        profile = profileRepo.save(profile);

        return DtoMapper.toProfileResponse(profile);
    }

    @Transactional
    public void deleteProfile(Long userId, String profileId) {
        UserProfile profile = profileRepo.findByUserIdAndProfileId(userId, profileId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Profile not found"));
        if (profile.isDefaultProfile()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Default profiles cannot be deleted");
        }
        profileRepo.delete(profile);
    }

    public PreferencesResponse getPreferences(Long userId) {
        return DtoMapper.toPreferencesResponse(getUserOrThrow(userId));
    }

    @Transactional
    public PreferencesResponse updatePreferences(Long userId, UpdatePreferencesRequest request) {
        UserAccount user = getUserOrThrow(userId);
        if (request.autoplay() != null)
            user.setAutoplay(request.autoplay());
        if (request.notifications() != null)
            user.setNotifications(request.notifications());
        if (request.dataSaver() != null)
            user.setDataSaver(request.dataSaver());
        user = userRepo.save(user);
        return DtoMapper.toPreferencesResponse(user);
    }

    public UserAccount getUserOrThrow(Long userId) {
        return userRepo.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    private AuthResponse buildAuthResponse(UserAccount user, String token) {
        List<ProfileResponse> profiles = profileRepo
                .findByUserIdOrderByDefaultProfileDescDbIdAsc(user.getId())
                .stream()
                .map(DtoMapper::toProfileResponse)
                .toList();

        ActiveSubscriptionResponse activeSub = paymentService.getCurrentSubscription(user.getId());
        UserSubscription sub = subscriptionRepo.findByUserId(user.getId()).orElse(null);

        List<String> favorites = favoriteRepo.findByUserIdOrderByCreatedAtAsc(user.getId())
                .stream()
                .map(UserFavorite::getMediaId)
                .toList();

        Map<String, Map<String, Integer>> watchCounts = new LinkedHashMap<>();
        for (ProfileWatchRecord record : watchRepo.findByUserId(user.getId())) {
            watchCounts.computeIfAbsent(record.getProfileId(), k -> new LinkedHashMap<>())
                    .put(record.getMediaId(), record.getWatchCount());
        }

        return new AuthResponse(
                token,
                DtoMapper.toUserResponse(user, sub),
                profiles,
                DtoMapper.toPreferencesResponse(user),
                activeSub,
                favorites,
                watchCounts);
    }
}
