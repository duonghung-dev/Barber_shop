
package com.example.barber_shop;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.barber_shop.data.remote.api.HealthApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.IOException;

import retrofit2.Response;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

@RunWith(AndroidJUnit4.class)
public class HealthApiInstrumentedTest {

    @Test
    public void testBackendConnection() {

        HealthApi healthApi = RetrofitClient
                .getInstance()
                .create(HealthApi.class);

        try {

            Response<ApiResponse<Void>> response =
                    healthApi.checkHealth().execute();

            assertEquals(200, response.code());

            ApiResponse<Void> body = response.body();

            assertNotNull(body);
            assertTrue(body.isSuccess());

            assertEquals(
                    "BarberUpdate Backend is running",
                    body.getMessage()
            );

        } catch (IOException e) {

            fail("Khong the ket noi Backend: " + e.getMessage());

        }
    }
}
