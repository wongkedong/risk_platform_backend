package com.jxrisk.app.platform.auth;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

/**
 * Image captcha backed by {@code sys_captcha_code}. Each captcha is single-use: the row is
 * removed on verification so replaying the same {@code captchaId} is rejected.
 */
@Service
public class CaptchaService {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final AuthRepository repository;
    private final PlatformSecurityProperties properties;
    private final SecureRandom random = new SecureRandom();

    public CaptchaService(AuthRepository repository, PlatformSecurityProperties properties) {
        this.repository = repository;
        this.properties = properties;
    }

    public CaptchaResult generate() {
        int length = Math.max(4, properties.getCaptcha().getLength());
        String value = randomCode(length);
        String captchaId = UUID.randomUUID().toString().replace("-", "");
        Instant expiration = Instant.now().plus(properties.getCaptcha().getTtl());
        repository.insertCaptcha(captchaId, value, expiration);
        return new CaptchaResult(captchaId, renderBase64(value), properties.getCaptcha().getTtl().toSeconds());
    }

    public void verify(String captchaId, String captchaCode) {
        if (!properties.getCaptcha().isEnabled()) {
            return;
        }
        if (captchaId == null || captchaId.isBlank() || captchaCode == null || captchaCode.isBlank()) {
            throw invalid();
        }
        AuthRepository.CaptchaRow row = repository.findCaptcha(captchaId).orElseThrow(this::invalid);
        repository.deleteCaptcha(captchaId);
        if (row.expirationTime() == null || Instant.now().isAfter(row.expirationTime())) {
            throw invalid();
        }
        if (!row.value().trim().equalsIgnoreCase(captchaCode.trim())) {
            throw invalid();
        }
    }

    private PlatformException invalid() {
        return new PlatformException(ErrorCode.INVALID_PARAMETER, "验证码错误或已过期");
    }

    private String randomCode(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }

    private String renderBase64(String value) {
        int width = 120;
        int height = 40;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(244, 247, 252));
            g.fillRect(0, 0, width, height);
            for (int i = 0; i < 6; i++) {
                g.setColor(new Color(180 + random.nextInt(50), 190 + random.nextInt(50),
                        200 + random.nextInt(45)));
                g.drawLine(random.nextInt(width), random.nextInt(height),
                        random.nextInt(width), random.nextInt(height));
            }
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 26));
            for (int i = 0; i < value.length(); i++) {
                g.setColor(new Color(20 + random.nextInt(100), 40 + random.nextInt(100),
                        80 + random.nextInt(100)));
                int x = 14 + i * 26;
                int y = 28 + random.nextInt(6);
                g.drawString(String.valueOf(value.charAt(i)), x, y);
            }
        } finally {
            g.dispose();
        }
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to render captcha image", ex);
        }
    }

    public record CaptchaResult(String captchaId, String imageBase64, long expiresInSeconds) {
        public CaptchaResult {
            // normalize expired style values if needed
            imageBase64 = imageBase64 == null ? "" : imageBase64;
        }
    }
}
