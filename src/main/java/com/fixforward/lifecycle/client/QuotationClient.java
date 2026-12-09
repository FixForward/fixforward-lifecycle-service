package com.fixforward.lifecycle.client;

import java.util.List;
import java.util.UUID;

public interface QuotationClient {

    List<QuotationSnapshot> findForRepairRequest(UUID repairRequestId, String authorizationHeader);
}
