package com.sep.clientservice.portal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sep.clientservice.client.Client;
import com.sep.clientservice.client.ClientRepository;
import com.sep.clientservice.common.ApiException;
import com.sep.clientservice.common.Audit;
import com.sep.clientservice.merchant.MerchantPaymentMethodService;
import com.sep.clientservice.merchant.MerchantRepository;
import com.sep.clientservice.portal.PortalDtos.ClientOverview;
import com.sep.clientservice.portal.PortalDtos.UpdateUrlsRequest;

import lombok.RequiredArgsConstructor;

/** Client portal: a client sees and changes only its own data (the client id comes from the token). */
@Service
@RequiredArgsConstructor
public class ClientPortalService {

    private final ClientRepository clients;
    private final MerchantRepository merchants;
    private final MerchantPaymentMethodService merchantMethods;

    @Transactional(readOnly = true)
    public ClientOverview overview(Long clientId) {
        return overview(client(clientId));
    }

    @Transactional
    public ClientOverview updateUrls(Long clientId, UpdateUrlsRequest request, String actor) {
        Client client = client(clientId);
        client.setWebhookUrl(request.webhookUrl());
        client.setSuccessUrl(request.successUrl());
        client.setFailedUrl(request.failedUrl());
        client.setErrorUrl(request.errorUrl());
        Audit.success("client-urls-update", actor, "client.id", clientId);
        return overview(client);
    }

    private ClientOverview overview(Client client) {
        return new ClientOverview(client.getId(), client.getName(), client.getWebhookUrl(), client.getSuccessUrl(),
                client.getFailedUrl(), client.getErrorUrl(),
                merchants.findByClientIdOrderByName(client.getId()).stream()
                        .map(merchant -> merchantMethods.view(merchant, false))
                        .toList());
    }

    private Client client(Long clientId) {
        return clients.findById(clientId).orElseThrow(() -> ApiException.notFound("Client not found"));
    }
}
