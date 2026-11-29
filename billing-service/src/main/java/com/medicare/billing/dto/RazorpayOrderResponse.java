
package com.medicare.billing.dto;

public class RazorpayOrderResponse {

    private Long invoiceId;
    private String razorpayOrderId;
    private String razorpayKeyId;
    private Long amount;
    private String currency;

    public RazorpayOrderResponse() {
    }

    public RazorpayOrderResponse(
            Long invoiceId,
            String razorpayOrderId,
            String razorpayKeyId,
            Long amount,
            String currency) {

        this.invoiceId = invoiceId;
        this.razorpayOrderId = razorpayOrderId;
        this.razorpayKeyId = razorpayKeyId;
        this.amount = amount;
        this.currency = currency;
    }

    public Long getInvoiceId() {
        return invoiceId;
    }

    public String getRazorpayOrderId() {
        return razorpayOrderId;
    }

    public String getRazorpayKeyId() {
        return razorpayKeyId;
    }

    public Long getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }
}
