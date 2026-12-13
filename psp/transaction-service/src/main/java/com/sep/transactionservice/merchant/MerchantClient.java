package com.sep.transactionservice.merchant;



public interface MerchantClient {


    MerchantInfo verify(String merchantId, String apiKey);

    MerchantInfo getMerchant(String merchantId);
}
