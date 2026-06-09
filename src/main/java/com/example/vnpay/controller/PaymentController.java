package com.example.vnpay.controller;

import com.example.vnpay.config.VnpayConfig;
import com.example.vnpay.util.VnpayUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;

@Controller
public class PaymentController {

    private final VnpayConfig vnpayConfig;

    public PaymentController(VnpayConfig vnpayConfig) {
        this.vnpayConfig = vnpayConfig;
    }

    /** Trang chu: form nhap so tien. */
    @GetMapping("/")
    public String home() {
        return "index";
    }

    /**
     * Tao Payment URL va chuyen huong nguoi dung sang VNPAY.
     */
    @GetMapping("/create-payment")
    public String createPayment(@RequestParam("amount") long amount,
                                @RequestParam(value = "bankCode", required = false) String bankCode,
                                HttpServletRequest request) {

        String vnpVersion = vnpayConfig.getVersion();
        String vnpCommand = vnpayConfig.getCommand();
        String orderType = vnpayConfig.getOrderType();

        // Ma giao dich cua he thong (don hang). Phai la duy nhat.
        String vnpTxnRef = VnpayUtil.getRandomNumber(8);
        String vnpIpAddr = VnpayUtil.getIpAddress(request);
        String vnpTmnCode = vnpayConfig.getTmnCode();

        Map<String, String> vnpParams = new HashMap<>();
        vnpParams.put("vnp_Version", vnpVersion);
        vnpParams.put("vnp_Command", vnpCommand);
        vnpParams.put("vnp_TmnCode", vnpTmnCode);
        // VNPAY yeu cau so tien nhan 100 (don vi nho nhat cua VND)
        vnpParams.put("vnp_Amount", String.valueOf(amount * 100L));
        vnpParams.put("vnp_CurrCode", "VND");

        if (bankCode != null && !bankCode.isEmpty()) {
            vnpParams.put("vnp_BankCode", bankCode);
        }

        vnpParams.put("vnp_TxnRef", vnpTxnRef);
        vnpParams.put("vnp_OrderInfo", "Thanh toan don hang:" + vnpTxnRef);
        vnpParams.put("vnp_OrderType", orderType);
        vnpParams.put("vnp_Locale", "vn");
        vnpParams.put("vnp_ReturnUrl", vnpayConfig.getReturnUrl());
        vnpParams.put("vnp_IpAddr", vnpIpAddr);

        // Thoi gian tao va het han giao dich
        Calendar cld = Calendar.getInstance(TimeZone.getTimeZone("Etc/GMT+7"));
        SimpleDateFormat formatter = new SimpleDateFormat("yyyyMMddHHmmss");
        String vnpCreateDate = formatter.format(cld.getTime());
        vnpParams.put("vnp_CreateDate", vnpCreateDate);

        cld.add(Calendar.MINUTE, 15);
        String vnpExpireDate = formatter.format(cld.getTime());
        vnpParams.put("vnp_ExpireDate", vnpExpireDate);

        // Sap xep tham so theo alphabet va build chuoi hash + query
        List<String> fieldNames = new ArrayList<>(vnpParams.keySet());
        Collections.sort(fieldNames);
        StringBuilder hashData = new StringBuilder();
        StringBuilder query = new StringBuilder();
        Iterator<String> itr = fieldNames.iterator();
        while (itr.hasNext()) {
            String fieldName = itr.next();
            String fieldValue = vnpParams.get(fieldName);
            if (fieldValue != null && !fieldValue.isEmpty()) {
                // Build hash data (ten field giu nguyen, value url-encode)
                hashData.append(fieldName);
                hashData.append('=');
                hashData.append(URLEncoder.encode(fieldValue, StandardCharsets.US_ASCII));
                // Build query (ca ten field va value deu url-encode)
                query.append(URLEncoder.encode(fieldName, StandardCharsets.US_ASCII));
                query.append('=');
                query.append(URLEncoder.encode(fieldValue, StandardCharsets.US_ASCII));
                if (itr.hasNext()) {
                    query.append('&');
                    hashData.append('&');
                }
            }
        }

        String queryUrl = query.toString();
        String vnpSecureHash = VnpayUtil.hmacSHA512(vnpayConfig.getHashSecret(), hashData.toString());
        queryUrl += "&vnp_SecureHash=" + vnpSecureHash;

        String paymentUrl = vnpayConfig.getPayUrl() + "?" + queryUrl;
        return "redirect:" + paymentUrl;
    }

    /**
     * Nhan ket qua tra ve tu VNPAY, tinh lai ma bam de xac thuc, hien thi ket qua.
     */
    @GetMapping("/vnpay-return")
    public String vnpayReturn(HttpServletRequest request, Model model) {

        // Thu thap toan bo tham so vnp_ tra ve
        Map<String, String> fields = new HashMap<>();
        for (Enumeration<String> params = request.getParameterNames(); params.hasMoreElements(); ) {
            String fieldName = params.nextElement();
            String fieldValue = request.getParameter(fieldName);
            if (fieldValue != null && !fieldValue.isEmpty()) {
                fields.put(fieldName, fieldValue);
            }
        }

        String vnpSecureHash = fields.get("vnp_SecureHash");
        // Loai bo 2 truong nay truoc khi tinh lai hash
        fields.remove("vnp_SecureHash");
        fields.remove("vnp_SecureHashType");

        // Tinh lai ma bam tu du lieu nhan duoc
        String signValue = VnpayUtil.hashAllFields(fields, vnpayConfig.getHashSecret());

        boolean validSignature = signValue.equalsIgnoreCase(vnpSecureHash);
        String responseCode = request.getParameter("vnp_ResponseCode");
        String transactionStatus = request.getParameter("vnp_TransactionStatus");

        // Giao dich thanh cong khi: chu ky hop le VA ma phan hoi = 00
        boolean success = validSignature
                && "00".equals(responseCode)
                && "00".equals(transactionStatus);

        model.addAttribute("validSignature", validSignature);
        model.addAttribute("success", success);
        model.addAttribute("responseCode", responseCode);

        // Cac du lieu quan trong de render len trang ket qua
        model.addAttribute("orderId", request.getParameter("vnp_TxnRef"));
        model.addAttribute("transactionNo", request.getParameter("vnp_TransactionNo"));
        model.addAttribute("bankCode", request.getParameter("vnp_BankCode"));
        model.addAttribute("bankTranNo", request.getParameter("vnp_BankTranNo"));
        model.addAttribute("cardType", request.getParameter("vnp_CardType"));
        model.addAttribute("orderInfo", request.getParameter("vnp_OrderInfo"));
        model.addAttribute("responseMessage", mapResponseCode(responseCode));

        // Dinh dang so tien (chia 100)
        String rawAmount = request.getParameter("vnp_Amount");
        if (rawAmount != null && !rawAmount.isEmpty()) {
            long amount = Long.parseLong(rawAmount) / 100L;
            model.addAttribute("amount", String.format("%,d", amount));
        } else {
            model.addAttribute("amount", null);
        }

        // Dinh dang thoi gian thanh toan yyyyMMddHHmmss -> dd/MM/yyyy HH:mm:ss
        String payDate = request.getParameter("vnp_PayDate");
        model.addAttribute("payDate", formatPayDate(payDate));

        return "result";
    }

    /** Chuyen format thoi gian VNPAY (yyyyMMddHHmmss) sang dang de doc. */
    private String formatPayDate(String payDate) {
        if (payDate == null || payDate.length() != 14) {
            return payDate;
        }
        try {
            SimpleDateFormat in = new SimpleDateFormat("yyyyMMddHHmmss");
            SimpleDateFormat out = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss");
            return out.format(in.parse(payDate));
        } catch (Exception e) {
            return payDate;
        }
    }

    /** Anh xa mot so ma phan hoi pho bien cua VNPAY sang mo ta tieng Viet. */
    private String mapResponseCode(String code) {
        if (code == null) return "Khong xac dinh";
        switch (code) {
            case "00": return "Giao dich thanh cong";
            case "07": return "Giao dich bi nghi ngo (gian lan, bat thuong)";
            case "09": return "The/Tai khoan chua dang ky Internet Banking";
            case "10": return "Xac thuc thong tin the/tai khoan khong dung qua 3 lan";
            case "11": return "Het han cho thanh toan";
            case "12": return "The/Tai khoan bi khoa";
            case "13": return "Sai mat khau OTP";
            case "24": return "Khach hang huy giao dich";
            case "51": return "Tai khoan khong du so du";
            case "65": return "Tai khoan vuot han muc giao dich trong ngay";
            case "75": return "Ngan hang thanh toan dang bao tri";
            case "79": return "Sai mat khau thanh toan qua so lan quy dinh";
            default: return "Giao dich khong thanh cong (ma " + code + ")";
        }
    }
}
