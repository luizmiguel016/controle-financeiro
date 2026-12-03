package com.ifpr.backend.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.ifpr.backend.controller.AuthController;
import com.ifpr.backend.controller.CategoryController;
import com.ifpr.backend.controller.TransactionController;
import com.ifpr.backend.controller.UserController;
import com.ifpr.backend.controller.WalletController;
import com.ifpr.backend.controller.WalletMemberController;
import com.ifpr.backend.dto.TokenResponseDTO;
import com.ifpr.backend.dto.UserLoginDTO;
import com.ifpr.backend.dto.UserRegistrationDTO;
import com.ifpr.backend.dto.UserResponseDTO;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.service.AuthenticationService;
import com.ifpr.backend.service.CategoryService;
import com.ifpr.backend.service.TransactionService;
import com.ifpr.backend.service.UserService;
import com.ifpr.backend.service.WalletMemberService;
import com.ifpr.backend.service.WalletService;

@WebMvcTest(controllers = {
        AuthController.class,
        UserController.class,
        CategoryController.class,
        WalletController.class,
        WalletMemberController.class,
        TransactionController.class
})
@AutoConfigureMockMvc(addFilters = false)
@Import(ApiVersioningConfig.class)
class ApiVersioningConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RequestMappingHandlerMapping handlerMapping;

    @MockitoBean
    private AuthenticationService authenticationService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private CategoryService categoryService;

    @MockitoBean
    private WalletService walletService;

    @MockitoBean
    private WalletMemberService walletMemberService;

    @MockitoBean
    private TransactionService transactionService;

    @Test
    void shouldExposeVersionedLoginEndpoint() throws Exception {

        when(authenticationService.login(
                any(UserLoginDTO.class)
        )).thenReturn(
                new TokenResponseDTO(
                        "test-access-token",
                        "Bearer"
                )
        );

        mockMvc.perform(
                post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "qa@example.com",
                                  "password": "SenhaTeste123"
                                }
                                """)
        )
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.accessToken")
                                .value("test-access-token")
                );
    }

    @Test
    void shouldExposeVersionedRegistrationEndpoint()
            throws Exception {

        when(userService.register(
                any(UserRegistrationDTO.class)
        )).thenReturn(
                new UserResponseDTO(
                        7L,
                        "Pessoa QA",
                        "qa@example.com",
                        LocalDateTime.of(2026, 12, 2, 10, 0)
                )
        );

        mockMvc.perform(
                post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Pessoa QA",
                                  "email": "qa@example.com",
                                  "password": "SenhaTeste123"
                                }
                                """)
        )
                .andExpect(status().isCreated())
                .andExpect(
                        jsonPath("$.id").value(7)
                );
    }

    @Test
    void shouldExposeVersionedFinancialResources()
            throws Exception {

        when(categoryService.listOwned(
                nullable(User.class)
        )).thenReturn(List.of());

        when(walletService.listAccessible(
                nullable(User.class)
        )).thenReturn(List.of());

        when(walletMemberService.listMembers(
                eq(10L),
                nullable(User.class)
        )).thenReturn(Optional.of(List.of()));

        when(transactionService.listByWallet(
                eq(10L),
                nullable(User.class)
        )).thenReturn(Optional.of(List.of()));

        mockMvc.perform(
                get("/api/v1/categories")
        )
                .andExpect(status().isOk());

        mockMvc.perform(
                get("/api/v1/wallets")
        )
                .andExpect(status().isOk());

        mockMvc.perform(
                get("/api/v1/wallets/10/members")
        )
                .andExpect(status().isOk());

        mockMvc.perform(
                get("/api/v1/transactions")
                        .param("walletId", "10")
        )
                .andExpect(status().isOk());
    }

    @Test
    void shouldRegisterOnlyVersionedRoutes() {

        assertTrue(isMapped("/api/v1/auth/login"));
        assertTrue(isMapped("/api/v1/auth/register"));
        assertTrue(isMapped("/api/v1/auth/me"));
        assertTrue(isMapped("/api/v1/categories"));
        assertTrue(isMapped("/api/v1/wallets"));
        assertTrue(isMapped("/api/v1/wallets/{walletId}/members"));
        assertTrue(isMapped("/api/v1/transactions"));

        assertFalse(isMapped("/auth/login"));
        assertFalse(isMapped("/auth/register"));
        assertFalse(isMapped("/auth/me"));
        assertFalse(isMapped("/categories"));
        assertFalse(isMapped("/wallets"));
        assertFalse(isMapped("/wallets/{walletId}/members"));
        assertFalse(isMapped("/transactions"));
    }

    private boolean isMapped(String path) {

        return handlerMapping.getHandlerMethods()
                .keySet()
                .stream()
                .anyMatch(mapping ->
                        mapping.getPatternValues().contains(path)
                );
    }
}
