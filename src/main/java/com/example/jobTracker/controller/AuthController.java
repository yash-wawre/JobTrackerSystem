package com.example.jobTracker.controller;

import com.example.jobTracker.model.Application;
import com.example.jobTracker.model.User;
import com.example.jobTracker.repository.ApplicationRepository;
import com.example.jobTracker.repository.UserRepository;
import com.example.jobTracker.service.UserService;

import jakarta.validation.Valid;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.Principal;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.core.Authentication;   // ✅ CORRECT ONE
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AuthController {

    private final UserService userService;
    private final ApplicationRepository applicationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    public AuthController(UserService userService, ApplicationRepository applicationRepository) {
        this.userService = userService;
        this.applicationRepository = applicationRepository;
    }

    // -------------------- LOGIN & DASHBOARD --------------------
    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model,@AuthenticationPrincipal OAuth2User principal) {

        if (principal == null) {
            return "redirect:/login";
        }

        // 🔹 Get email from Google
        String email = principal.getAttribute("email");

        // 🔹 Fetch user from DB
        User user = userRepository.findByEmail(email)
                .orElseGet(() -> {
                    User newUser = new User();
                    newUser.setEmail(email);
                    newUser.setName(principal.getAttribute("name"));
                    newUser.setRole("USER");
                    newUser.setPassword("OAUTH_USER");
                    return userRepository.save(newUser);
                });


        // =========================
        // STATUS COUNTS
        // =========================
        long total = applicationRepository.countByUser(user);
        long applied = applicationRepository.countByUserAndStatus(user, "APPLIED");
        long response = applicationRepository.countByUserAndStatus(user, "RESPONSE");
        long rejected = applicationRepository.countByUserAndStatus(user, "REJECTED");
        long pending = applicationRepository.countByUserAndStatus(user, "PENDING");

        // LinkedIn
        long linkedinApplied = applicationRepository.countByUserAndPlatformAndStatus(user, "LinkedIn", "APPLIED");
        long linkedinResponse = applicationRepository.countByUserAndPlatformAndStatus(user, "LinkedIn", "RESPONSE");
        long linkedinRejected = applicationRepository.countByUserAndPlatformAndStatus(user, "LinkedIn", "REJECTED");

        // Indeed
        long indeedApplied = applicationRepository.countByUserAndPlatformAndStatus(user, "Indeed", "APPLIED");
        long indeedResponse = applicationRepository.countByUserAndPlatformAndStatus(user, "Indeed", "RESPONSE");
        long indeedRejected = applicationRepository.countByUserAndPlatformAndStatus(user, "Indeed", "REJECTED");

        // Naukri
        long naukriApplied = applicationRepository.countByUserAndPlatformAndStatus(user, "Naukri", "APPLIED");
        long naukriResponse = applicationRepository.countByUserAndPlatformAndStatus(user, "Naukri", "RESPONSE");
        long naukriRejected = applicationRepository.countByUserAndPlatformAndStatus(user, "Naukri", "REJECTED");

        // Other
        long otherApplied = applicationRepository.countByUserAndPlatformAndStatus(user, "Other", "APPLIED");
        long otherResponse = applicationRepository.countByUserAndPlatformAndStatus(user, "Other", "REJECTED");
        long otherRejected = applicationRepository.countByUserAndPlatformAndStatus(user, "Other", "REJECTED");

        // =========================
        // MODEL ATTRIBUTES
        // =========================
        model.addAttribute("user", user);
        model.addAttribute("name", principal.getAttribute("name"));
        model.addAttribute("email", email);
        model.addAttribute("picture", principal.getAttribute("picture"));

        model.addAttribute("total", total);
        model.addAttribute("applied", applied);
        model.addAttribute("response", response);
        model.addAttribute("rejected", rejected);
        model.addAttribute("pending", pending);

        model.addAttribute("linkedinApplied", linkedinApplied);
        model.addAttribute("linkedinResponse", linkedinResponse);
        model.addAttribute("linkedinRejected", linkedinRejected);

        model.addAttribute("indeedApplied", indeedApplied);
        model.addAttribute("indeedResponse", indeedResponse);
        model.addAttribute("indeedRejected", indeedRejected);

        model.addAttribute("naukriApplied", naukriApplied);
        model.addAttribute("naukriResponse", naukriResponse);
        model.addAttribute("naukriRejected", naukriRejected);

        model.addAttribute("otherApplied", otherApplied);
        model.addAttribute("otherResponse", otherResponse);
        model.addAttribute("otherRejected", otherRejected);

        return "dashboard";
    }
    @GetMapping("/profile")
    public String profile(Model model,
                          Authentication authentication) {

        System.out.println("PROFILE PAGE CALLED");

        User user = null;

        // ✅ OAuth Login
        if (authentication instanceof OAuth2AuthenticationToken token) {

            OAuth2User oauthUser = token.getPrincipal();

            String email = oauthUser.getAttribute("email");
            String name = oauthUser.getAttribute("name");
            String picture = oauthUser.getAttribute("picture");

            System.out.println("OAuth Email: " + email);

            user = userService.findByEmail(email);

            if (user == null) {
                user = new User();
                user.setEmail(email);
                user.setName(name);
                user.setImagePath(picture);
                user.setRole("USER");

                userService.saveUser(user);

                System.out.println("New OAuth user created!");
            }
        }

        // ✅ Normal Login (Form Login)
        else if (authentication != null) {

            String email = authentication.getName();

            System.out.println("Form Login Email: " + email);

            user = userService.findByEmail(email);
        }

        model.addAttribute("user", user != null ? user : new User());

        return "profile";
    }
    // Profile update
    @PostMapping("/profile/update")
    public String updateProfile(@RequestParam("name") String name,
                                @RequestParam("image") MultipartFile file,
                                @AuthenticationPrincipal OAuth2User oauthUser) throws IOException {

        if (oauthUser == null) {
            return "redirect:/login";
        }

        String email = oauthUser.getAttribute("email");

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        user.setName(name);

        // 🔥 If file selected
        if (!file.isEmpty()) {

            String uploadDir = "uploads/";
            String fileName = UUID.randomUUID() + "_" + file.getOriginalFilename();

            Path path = Paths.get(uploadDir + fileName);
            Files.createDirectories(path.getParent());
            Files.write(path, file.getBytes());

            user.setImagePath("/uploads/" + fileName);
        }

        userRepository.save(user);

        return "redirect:/profile?success";
    }
    // -------------------- APPLICATIONS --------------------
    @GetMapping("/applications")
    public String showApplications(Model model,
                                   @AuthenticationPrincipal OAuth2User oauthUser) {

        if (oauthUser == null) {
            return "redirect:/login";
        }

        String email = oauthUser.getAttribute("email");

        User user = userRepository.findByEmail(email)
                .orElseGet(() -> {
                    User newUser = new User();
                    newUser.setEmail(email);
                    newUser.setName(oauthUser.getAttribute("name"));
                    newUser.setRole("ROLE_USER");
                    newUser.setPassword("OAUTH_USER");
                    return userRepository.save(newUser);
                });

        List<Application> apps = applicationRepository.findByUser(user);

        model.addAttribute("applications", apps);
        model.addAttribute("application", new Application());

        return "applications";
    }

    @PostMapping("/applications/save")
    public String saveApplication(@ModelAttribute Application application,
                                  @AuthenticationPrincipal OAuth2User oauthUser) {

        if (oauthUser == null) {
            return "redirect:/login";
        }

        String email = oauthUser.getAttribute("email");

        User user = userRepository.findByEmail(email)
                .orElseGet(() -> {
                    User newUser = new User();
                    newUser.setEmail(email);
                    newUser.setName(oauthUser.getAttribute("name"));
                    newUser.setRole("ROLE_USER");
                    newUser.setPassword("OAUTH_USER");
                    return userRepository.save(newUser);
                });

        application.setUser(user);
        applicationRepository.save(application);

        return "redirect:/applications";
    }

    // For regular logged-in users (non-OAuth)
    @PostMapping("/saveApplication")
    public String saveApplication(@ModelAttribute Application application,
                                  Principal principal) {

        String email = principal.getName();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        application.setUser(user);
        applicationRepository.save(application);

        return "redirect:/applications";
    }
   }