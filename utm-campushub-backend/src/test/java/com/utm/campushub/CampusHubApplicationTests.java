package com.utm.campushub;

import com.utm.campushub.common.response.ApiResponse;
import com.utm.campushub.common.response.ErrorCode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CampusHubApplicationTests {

    @Test
    void apiResponseContractWorks() {
        ApiResponse<String> ok = ApiResponse.ok("ready");
        assertEquals(200, ok.code());
        assertEquals("ready", ok.data());
        assertNotNull(ok.traceId());

        ApiResponse<Void> err = ApiResponse.fail(ErrorCode.STOCK_DEPLETED, null);
        assertEquals(4001, err.code());
    }
}
