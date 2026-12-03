package com.ifpr.backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.ifpr.backend.config.ApiVersioningConfig;
import com.ifpr.backend.config.SecurityConfig;
import com.ifpr.backend.dto.TransactionCreationDTO;
import com.ifpr.backend.dto.TransactionResponseDTO;
import com.ifpr.backend.entity.TransactionType;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.repository.UserRepository;
import com.ifpr.backend.security.JwtService;
import com.ifpr.backend.service.TransactionService;

@WebMvcTest(controllers = WalletTransactionController.class)
@AutoConfigureMockMvc(addFilters = true)
@Import({
        SecurityConfig.class,
        ApiVersioningConfig.class,
        JwtService.class
})
@TestPropertySource(properties = {
        "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "jwt.expiration=60000"
})
class WalletTransactionSecurityIntegrationTest {

    private static final String URL =
            "/api/v1/wallets/10/transactions";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private TransactionService transactionService;

    @Test
    void shouldReturn401WhenListingWithoutToken()
            throws Exception {

        mockMvc.perform(get(URL))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(transactionService);
    }

    @Test
    void shouldReturn401WhenCreatingWithoutToken()
            throws Exception {

        mockMvc.perform(
                post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validRequestBody())
        )
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(transactionService);
    }

    @Test
    void shouldReturn401ForInvalidJwt()
            throws Exception {

        mockMvc.perform(
                get(URL)
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer invalid.token.value"
                        )
        )
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(transactionService);
    }

    @Test
    void shouldReturn401WhenJwtUserNoLongerExists()
            throws Exception {

        User deletedUser = createUser(99L);

        String token = jwtService.generateToken(deletedUser);

        when(userRepository.findById(99L))
                .thenReturn(Optional.empty());

        mockMvc.perform(
                get(URL)
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token
                        )
        )
                .andExpect(status().isUnauthorized());

        verify(userRepository).findById(99L);

        verifyNoInteractions(transactionService);
    }

    @Test
    void shouldListTransactionsWithValidJwt()
            throws Exception {

        User requester = createUser(3L);

        String token = jwtService.generateToken(requester);

        when(userRepository.findById(3L))
                .thenReturn(Optional.of(requester));

        when(transactionService.listByWallet(
                eq(10L),
                same(requester)
        )).thenReturn(Optional.of(List.of()));

        mockMvc.perform(
                get(URL)
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token
                        )
        )
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(transactionService).listByWallet(
                10L,
                requester
        );
    }

    @Test
    void shouldReturn404WhenUserIsNotWalletMember()
            throws Exception {

        User outsider = createUser(6L);

        String token = jwtService.generateToken(outsider);

        when(userRepository.findById(6L))
                .thenReturn(Optional.of(outsider));

        when(transactionService.listByWallet(
                eq(10L),
                same(outsider)
        )).thenReturn(Optional.empty());

        mockMvc.perform(
                get(URL)
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token
                        )
        )
                .andExpect(status().isNotFound());

        verify(transactionService).listByWallet(
                10L,
                outsider
        );
    }

    @Test
    void shouldReturn403WhenWritePermissionIsDenied()
            throws Exception {

        User viewer = createUser(5L);

        String token = jwtService.generateToken(viewer);

        when(userRepository.findById(5L))
                .thenReturn(Optional.of(viewer));

        when(transactionService.createInWallet(
                eq(10L),
                any(TransactionCreationDTO.class),
                same(viewer)
        )).thenThrow(
                new AccessDeniedException(
                        "Somente proprietário ou editor podem modificar transações"
                )
        );

        mockMvc.perform(
                post(URL)
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validRequestBody())
        )
                .andExpect(status().isForbidden())
                .andExpect(
                        jsonPath("$.message").value(
                                "Somente proprietário ou editor podem modificar transações"
                        )
                );
    }

    @Test
    void shouldReturn201WhenAuthenticatedUserCanCreate()
            throws Exception {

        User editor = createUser(4L);

        String token = jwtService.generateToken(editor);

        when(userRepository.findById(4L))
                .thenReturn(Optional.of(editor));

        when(transactionService.createInWallet(
                eq(10L),
                any(TransactionCreationDTO.class),
                same(editor)
        )).thenReturn(
                Optional.of(transactionResponse())
        );

        mockMvc.perform(
                post(URL)
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validRequestBody())
        )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(100))
                .andExpect(jsonPath("$.walletId").value(10))
                .andExpect(jsonPath("$.type").value("EXPENSE"));

        verify(transactionService).createInWallet(
                eq(10L),
                any(TransactionCreationDTO.class),
                same(editor)
        );
    }

    private User createUser(Long id) {

        User user = new User();

        user.setId(id);
        user.setName("Usuário Teste");
        user.setEmail("user" + id + "@example.com");

        return user;
    }

    private String validRequestBody() {

        return """
                {
                  "description": "Compra compartilhada",
                  "amount": 189.90,
                  "type": "EXPENSE",
                  "transactionDate": "2026-12-03",
                  "walletId": 10,
                  "categoryId": 30
                }
                """;
    }

    private TransactionResponseDTO transactionResponse() {

        return new TransactionResponseDTO(
                100L,
                "Compra compartilhada",
                new BigDecimal("189.90"),
                TransactionType.EXPENSE,
                LocalDate.of(2026, 12, 3),
                10L,
                30L,
                4L,
                LocalDateTime.of(2026, 12, 3, 10, 0)
        );
    }
}
