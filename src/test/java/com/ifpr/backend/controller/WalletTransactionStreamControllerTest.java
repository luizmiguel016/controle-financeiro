package com.ifpr.backend.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.ifpr.backend.config.ApiVersioningConfig;
import com.ifpr.backend.config.SecurityConfig;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.repository.UserRepository;
import com.ifpr.backend.repository.WalletMemberRepository;
import com.ifpr.backend.security.JwtService;
import com.ifpr.backend.service.WalletTransactionStreamService;

@WebMvcTest(
        controllers = WalletTransactionStreamController.class
)
@AutoConfigureMockMvc(addFilters = true)
@Import({
        ApiVersioningConfig.class,
        SecurityConfig.class,
        JwtService.class,
        WalletTransactionStreamService.class
})
@TestPropertySource(properties = {
        "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "jwt.expiration=60000"
})
class WalletTransactionStreamControllerTest {

    private static final String STREAM_URL =
            "/api/v1/wallets/10/transactions/stream";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private WalletMemberRepository walletMemberRepository;

    @Test
    void shouldReturn401WithoutJwt() throws Exception {

        mockMvc.perform(get(STREAM_URL))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(walletMemberRepository);
    }

    @Test
    void shouldReturn401WithInvalidJwt() throws Exception {

        mockMvc.perform(
                get(STREAM_URL)
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer invalid.token"
                        )
        )
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(walletMemberRepository);
    }

    @Test
    void shouldReturn401WhenJwtUserDoesNotExist()
            throws Exception {

        User deletedUser = createUser(99L);

        when(userRepository.findById(99L))
                .thenReturn(Optional.empty());

        mockMvc.perform(
                get(STREAM_URL)
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                bearer(deletedUser)
                        )
        )
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(walletMemberRepository);
    }

    @Test
    void shouldReturn404ForUserOutsideWallet()
            throws Exception {

        User outsider = createUser(6L);

        when(userRepository.findById(6L))
                .thenReturn(Optional.of(outsider));

        when(walletMemberRepository.existsByWallet_IdAndUser_Id(
                10L,
                6L
        )).thenReturn(false);

        mockMvc.perform(
                get(STREAM_URL)
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                bearer(outsider)
                        )
                        .accept(MediaType.TEXT_EVENT_STREAM)
        )
                .andExpect(status().isNotFound());

        verify(walletMemberRepository)
                .existsByWallet_IdAndUser_Id(10L, 6L);
    }

    @Test
    void shouldOpenStreamForWalletMember()
            throws Exception {

        User member = createUser(3L);

        when(userRepository.findById(3L))
                .thenReturn(Optional.of(member));

        when(walletMemberRepository.existsByWallet_IdAndUser_Id(
                10L,
                3L
        )).thenReturn(true);

        mockMvc.perform(
                get(STREAM_URL)
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                bearer(member)
                        )
                        .accept(MediaType.TEXT_EVENT_STREAM)
        )
                .andExpect(status().isOk())
                .andExpect(request().asyncStarted())
                .andExpect(
                        content().contentTypeCompatibleWith(
                                MediaType.TEXT_EVENT_STREAM
                        )
                );

        verify(walletMemberRepository)
                .existsByWallet_IdAndUser_Id(10L, 3L);
    }

    private User createUser(Long id) {

        User user = new User();

        user.setId(id);
        user.setName("Usuário de teste");
        user.setEmail("user" + id + "@example.com");

        return user;
    }

    private String bearer(User user) {

        return "Bearer " + jwtService.generateToken(user);
    }
}
