package com.contextlens.controller;

import com.contextlens.exception.GlobalExceptionHandler;
import com.contextlens.exception.TargetNotFoundException;
import com.contextlens.model.bundle.BundleMetadata;
import com.contextlens.model.bundle.ClassContext;
import com.contextlens.model.bundle.ContextBundle;
import com.contextlens.model.bundle.MethodContext;
import com.contextlens.service.ContextBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.net.URI;
import java.util.Collections;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ContextControllerTest {

    private MockMvc mockMvc;
    private ContextBuilder contextBuilder;

    @BeforeEach
    void setUp() {
        contextBuilder = Mockito.mock(ContextBuilder.class);
        ContextController controller = new ContextController(contextBuilder);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("GET /context with valid target and depth returns 200 OK")
    void testGetContextSuccess() throws Exception {
        String targetId = "com.example.service.OrderService#processOrder(Long)";

        ContextBundle bundle = new ContextBundle();
        MethodContext target = new MethodContext();
        target.setMethodId(targetId);
        target.setSignature("public Order processOrder(Long orderId)");
        target.setDirection("TARGET");
        bundle.setTargetMethod(target);
        bundle.setEnclosingClass(new ClassContext());
        bundle.setCallers(Collections.emptyList());
        bundle.setCallees(Collections.emptyList());
        bundle.setMetadata(new BundleMetadata("src/OrderService.java", 1, 10, "/repo"));
        bundle.setDroppedItems(Collections.emptyList());
        bundle.setWarnings(Collections.emptyList());

        Mockito.when(contextBuilder.getContext(eq(targetId), eq(2))).thenReturn(bundle);

        mockMvc.perform(get(URI.create("/context?target=com.example.service.OrderService%23processOrder(Long)&depth=2")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.targetMethod.methodId").value(targetId));
    }

    @Test
    @DisplayName("GET /context defaults depth to 1 when omitted")
    void testGetContextDefaultDepth() throws Exception {
        String targetId = "com.example.service.OrderService#processOrder(Long)";

        ContextBundle bundle = new ContextBundle();
        MethodContext target = new MethodContext();
        target.setMethodId(targetId);
        bundle.setTargetMethod(target);

        Mockito.when(contextBuilder.getContext(eq(targetId), eq(1))).thenReturn(bundle);

        mockMvc.perform(get("/context")
                .param("target", "com.example.service.OrderService#processOrder(Long)"))
                .andExpect(status().isOk());

        Mockito.verify(contextBuilder).getContext(eq(targetId), eq(1));
    }

    @Test
    @DisplayName("GET /context with negative depth returns 400 Bad Request")
    void testNegativeDepthReturns400() throws Exception {
        mockMvc.perform(get("/context")
                .param("target", "com.example.service.OrderService#processOrder(Long)")
                .param("depth", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("depth must be >= 0, got: -1"));
    }

    @Test
    @DisplayName("GET /context with missing target symbol returns 404 Not Found")
    void testNotFoundReturns404() throws Exception {
        String missingTarget = "com.example.DoesNotExist#missing()";
        Mockito.when(contextBuilder.getContext(eq(missingTarget), anyInt()))
                .thenThrow(new TargetNotFoundException("Method not found in RepoLens map: " + missingTarget));

        mockMvc.perform(get("/context")
                .param("target", missingTarget))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"));
    }

    @Test
    @DisplayName("GET /context with non-numeric depth returns 400 Bad Request")
    void testNonNumericDepthReturns400() throws Exception {
        mockMvc.perform(get("/context")
                .param("target", "com.example.service.OrderService#processOrder(Long)")
                .param("depth", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"));
    }

    @Test
    @DisplayName("GET /context without target returns 400 Bad Request")
    void testMissingTargetReturns400() throws Exception {
        mockMvc.perform(get("/context"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"));
    }
}
