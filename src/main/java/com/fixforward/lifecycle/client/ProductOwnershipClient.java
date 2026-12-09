package com.fixforward.lifecycle.client;

import java.util.UUID;

public interface ProductOwnershipClient {

    void verifyOwnedProduct(UUID productId, String authorizationHeader);
}
