package com.example.vnpay.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Cau hinh cac tham so bat buoc cua VNPAY.
 * Cac gia tri duoc nap tu file application.properties.
 */
@Component
public class VnpayConfig {

    /** URL cong thanh toan (moi truong sandbox/test). */
    @Value("${vnpay.pay-url}")
    private String payUrl;

    /** Ma website (Terminal ID) do VNPAY cap. */
    @Value("${vnpay.tmn-code}")
    private String tmnCode;

    /** Chuoi bi mat de tao/kiem tra ma bam (Secure Hash). */
    @Value("${vnpay.hash-secret}")
    private String hashSecret;

    /** Duong dan VNPAY chuyen huong nguoi dung tro lai sau khi thanh toan. */
    @Value("${vnpay.return-url}")
    private String returnUrl;

    /** Phien ban API cua VNPAY. */
    @Value("${vnpay.version}")
    private String version;

    /** Loai lenh (pay = thanh toan). */
    @Value("${vnpay.command}")
    private String command;

    /** Loai don hang. */
    @Value("${vnpay.order-type}")
    private String orderType;

    public String getPayUrl() {
        return payUrl;
    }

    public String getTmnCode() {
        return tmnCode;
    }

    public String getHashSecret() {
        return hashSecret;
    }

    public String getReturnUrl() {
        return returnUrl;
    }

    public String getVersion() {
        return version;
    }

    public String getCommand() {
        return command;
    }

    public String getOrderType() {
        return orderType;
    }
}
