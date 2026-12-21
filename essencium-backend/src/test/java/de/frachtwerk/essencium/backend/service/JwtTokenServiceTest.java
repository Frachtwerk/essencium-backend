/*
 * Copyright (C) 2026 Frachtwerk GmbH, Leopoldstraße 7C, 76133 Karlsruhe.
 *
 * This file is part of essencium-backend.
 *
 * essencium-backend is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * essencium-backend is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with essencium-backend. If not, see <http://www.gnu.org/licenses/>.
 */

package de.frachtwerk.essencium.backend.service;

import static de.frachtwerk.essencium.backend.service.JwtTokenService.CLAIM_FIRST_NAME;
import static de.frachtwerk.essencium.backend.service.JwtTokenService.CLAIM_LAST_NAME;
import static de.frachtwerk.essencium.backend.service.JwtTokenService.CLAIM_LOCALE;
import static de.frachtwerk.essencium.backend.service.JwtTokenService.CLAIM_RIGHTS;
import static de.frachtwerk.essencium.backend.service.JwtTokenService.CLAIM_ROLES;
import static de.frachtwerk.essencium.backend.service.JwtTokenService.CLAIM_UID;
import static de.frachtwerk.essencium.backend.service.JwtTokenService.PARENT_TOKEN_ID;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import de.frachtwerk.essencium.backend.api.data.service.UserServiceStub;
import de.frachtwerk.essencium.backend.api.data.user.UserStub;
import de.frachtwerk.essencium.backend.configuration.properties.OAuth2ClientRegistrationProperties;
import de.frachtwerk.essencium.backend.configuration.properties.auth.AppJwtProperties;
import de.frachtwerk.essencium.backend.model.SessionToken;
import de.frachtwerk.essencium.backend.model.SessionTokenType;
import de.frachtwerk.essencium.backend.model.exception.InvalidInputException;
import de.frachtwerk.essencium.backend.model.exception.NotAllowedException;
import de.frachtwerk.essencium.backend.model.representation.TokenRepresentation;
import de.frachtwerk.essencium.backend.repository.SessionTokenRepository;
import de.frachtwerk.essencium.backend.security.SessionTokenKeyLocator;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.ProtectedHeader;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.lang.reflect.Method;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import javax.crypto.SecretKey;
import org.apache.commons.lang3.RandomStringUtils;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;

@ExtendWith(MockitoExtension.class)
class JwtTokenServiceTest {

  @Mock SessionTokenRepository sessionTokenRepository;
  @Mock SessionTokenKeyLocator sessionTokenKeyLocator;
  AppJwtProperties appConfigJwtProperties;
  @Mock UserMailService userMailService;
  @Mock UserServiceStub userService;
  JwtTokenService jwtTokenService;

  @BeforeEach
  void setUp() {
    appConfigJwtProperties = new AppJwtProperties();
    appConfigJwtProperties.setIssuer(RandomStringUtils.secure().nextAlphabetic(5, 10));
    appConfigJwtProperties.setAccessTokenExpiration(86400);
    appConfigJwtProperties.setRefreshTokenExpiration(2592000);
    appConfigJwtProperties.setMaxSessionExpirationTime(2592000);
    appConfigJwtProperties.setCleanupInterval(3600);
    jwtTokenService =
        new JwtTokenService(
            sessionTokenRepository,
            sessionTokenKeyLocator,
            appConfigJwtProperties,
            userMailService);
    jwtTokenService.setUserService(userService);
  }

  @Test
  void loginTest() {
    UserStub user =
        UserStub.builder()
            .id(1L)
            .email(RandomStringUtils.secure().nextAlphabetic(5, 10) + "@frachtwerk.de")
            .firstName(RandomStringUtils.secure().nextAlphabetic(5, 10))
            .lastName(RandomStringUtils.secure().nextAlphabetic(5, 10))
            .locale(Locale.GERMAN)
            .build();

    when(sessionTokenRepository.save(any(SessionToken.class)))
        .thenAnswer(invocation -> {
          SessionToken sessionToken = invocation.getArgument(0);
          sessionToken.setId(UUID.randomUUID());
          return sessionToken;
        });

    String token = jwtTokenService.login(user.toEssenciumUserDetails(), "test");

    verify(sessionTokenRepository, times(1)).save(any(SessionToken.class));
    verify(userMailService, times(1))
        .sendLoginMail(eq(user.getEmail()), any(TokenRepresentation.class), eq(user.getLocale()));
    verifyNoMoreInteractions(sessionTokenRepository);
    assertNotNull(token);
    assertNotEquals("", token);
    assertTrue(
        Pattern.matches("^([a-zA-Z0-9_=]+)\\.([a-zA-Z0-9_=]+)\\.([a-zA-Z0-9_\\-+/=]*)", token));
  }

  @Test
  void createTokenAccessTest() {
    UserStub user =
        UserStub.builder()
            .id(42L)
            .email(RandomStringUtils.secureStrong().nextAlphanumeric(5, 10) + "@frachtwerk.de")
            .firstName(RandomStringUtils.secureStrong().nextAlphanumeric(5, 10))
            .lastName(RandomStringUtils.secureStrong().nextAlphanumeric(5, 10))
            .locale(Locale.ENGLISH)
            .build();

    when(sessionTokenRepository.save(any(SessionToken.class)))
        .thenAnswer(invocation -> {
          SessionToken sessionToken = invocation.getArgument(0);
          sessionToken.setId(UUID.randomUUID());
          return sessionToken;
        });
    String token =
        jwtTokenService.createToken(
            user.toEssenciumUserDetails(), SessionTokenType.ACCESS, "test", null, null);

    verify(sessionTokenRepository, times(1)).save(any(SessionToken.class));
    verifyNoInteractions(userMailService); // No email for access tokens
    verifyNoMoreInteractions(sessionTokenRepository);
    assertNotNull(token);
    assertNotEquals("", token);
    assertTrue(
        Pattern.matches("^([a-zA-Z0-9_=]+)\\.([a-zA-Z0-9_=]+)\\.([a-zA-Z0-9_\\-+/=]*)", token));
  }

  @Test
  void createTokenRefreshTest() {
    UserStub user =
        UserStub.builder()
            .id(1L)
            .email(RandomStringUtils.secure().nextAlphabetic(5, 10) + "@frachtwerk.de")
            .firstName(RandomStringUtils.secure().nextAlphabetic(5, 10))
            .lastName(RandomStringUtils.secure().nextAlphabetic(5, 10))
            .locale(Locale.FRENCH)
            .build();

    when(sessionTokenRepository.save(any(SessionToken.class)))
        .thenAnswer(invocation -> {
          SessionToken sessionToken = invocation.getArgument(0);
          sessionToken.setId(UUID.randomUUID());
          return sessionToken;
        });

    String token =
        jwtTokenService.createToken(
            user.toEssenciumUserDetails(), SessionTokenType.REFRESH, "test", null, null);

    verify(sessionTokenRepository, times(1)).save(any(SessionToken.class));
    verify(userMailService, times(1))
        .sendLoginMail(eq(user.getEmail()), any(TokenRepresentation.class), eq(user.getLocale()));
    verifyNoMoreInteractions(sessionTokenRepository);
    assertNotNull(token);
    assertNotEquals("", token);
    assertTrue(
        Pattern.matches("^([a-zA-Z0-9_=]+)\\.([a-zA-Z0-9_=]+)\\.([a-zA-Z0-9_\\-+/=]*)", token));
  }

  @Test
  void verifyTokenTest() {
    UserStub user =
        UserStub.builder()
            .id(1L)
            .email(RandomStringUtils.secure().nextAlphabetic(5, 10) + "@frachtwerk.de")
            .firstName(RandomStringUtils.secure().nextAlphabetic(5, 10))
            .lastName(RandomStringUtils.secure().nextAlphabetic(5, 10))
            .locale(Locale.GERMAN)
            .build();

    final SessionToken[] sessionToken = {null};

    when(sessionTokenRepository.save(any(SessionToken.class)))
        .thenAnswer(invocation -> {
          sessionToken[0] = invocation.getArgument(0);
          sessionToken[0].setId(UUID.randomUUID());
          return sessionToken[0];
        });

    String token =
        jwtTokenService.createToken(
            user.toEssenciumUserDetails(), SessionTokenType.ACCESS, "test", null, null);

    verify(sessionTokenRepository, times(1)).save(any(SessionToken.class));
    verifyNoInteractions(userMailService);
    verifyNoMoreInteractions(sessionTokenRepository);
    assertNotNull(token);
    assertNotEquals("", token);
    assertTrue(
        Pattern.matches("^([a-zA-Z0-9_=]+)\\.([a-zA-Z0-9_=]+)\\.([a-zA-Z0-9_\\-+/=]*)", token));

    when(sessionTokenKeyLocator.locate(any(ProtectedHeader.class)))
        .thenReturn(sessionToken[0].getKey());

    Jws<Claims> jws = jwtTokenService.verifyToken(token);
    Claims claims = jws.getPayload();
    Date issuedAt = claims.getIssuedAt();
    Date expiresAt = claims.getExpiration();

    assertThat(claims.getIssuer(), Matchers.is(appConfigJwtProperties.getIssuer()));
    assertThat(claims.getSubject(), Matchers.is(user.getUsername()));
    assertThat(claims.get("given_name", String.class), Matchers.is(user.getFirstName()));
    assertThat(claims.get("family_name", String.class), Matchers.is(user.getLastName()));
    assertThat(claims.get("uid", Long.class), Matchers.is(user.getId()));
    assertThat(claims.get("locale", String.class), Matchers.is(user.getLocale().toString()));
    assertThat(claims.get("custom_claim", String.class), Matchers.is("test_value"));
    assertThat(
        Duration.between(issuedAt.toInstant(), Instant.now()).getNano() / 1000, // millis
        Matchers.allOf(
            Matchers.greaterThan(0), Matchers.lessThan(5 * 1000 * 1000) // no older than 5 seconds
            ));

    assertThat(
        Duration.between(Instant.now(), expiresAt.toInstant()).getNano() / 1000, // millis
        Matchers.allOf(
            Matchers.lessThan(appConfigJwtProperties.getAccessTokenExpiration() * 1000 * 1000),
            Matchers.greaterThan(
                appConfigJwtProperties.getAccessTokenExpiration() - 5 * 1000 * 1000),
            Matchers.greaterThan(0)));
  }

  @Test
  void refreshTokenContainsOnlyMinimalClaims() {
    UserStub user =
        UserStub.builder()
            .id(1L)
            .email(RandomStringUtils.secure().nextAlphabetic(5, 10) + "@frachtwerk.de")
            .firstName(RandomStringUtils.secure().nextAlphabetic(5, 10))
            .lastName(RandomStringUtils.secure().nextAlphabetic(5, 10))
            .locale(Locale.GERMAN)
            .build();

    final SessionToken[] sessionToken = {null};

    when(sessionTokenRepository.save(any(SessionToken.class)))
        .thenAnswer(invocation -> {
          sessionToken[0] = invocation.getArgument(0);
          sessionToken[0].setId(UUID.randomUUID());
          return sessionToken[0];
        });

    String token =
        jwtTokenService.createToken(
            user.toEssenciumUserDetails(), SessionTokenType.REFRESH, "test", null, null);

    when(sessionTokenKeyLocator.locate(any(ProtectedHeader.class)))
        .thenReturn(sessionToken[0].getKey());

    Claims claims = jwtTokenService.verifyToken(token).getPayload();

    // Refresh token should contain only essential claims
    assertThat(claims.getIssuer(), Matchers.is(appConfigJwtProperties.getIssuer()));
    assertThat(claims.getSubject(), Matchers.is(user.getUsername()));
    assertNotNull(claims.getIssuedAt());
    assertNotNull(claims.getExpiration());

    // Refresh token should NOT contain user detail claims to keep size small
    assertNull(claims.get(CLAIM_FIRST_NAME));
    assertNull(claims.get(CLAIM_LAST_NAME));
    assertNull(claims.get(CLAIM_UID));
    assertNull(claims.get(CLAIM_ROLES));
    assertNull(claims.get(CLAIM_RIGHTS));
    assertNull(claims.get(CLAIM_LOCALE));
    assertNull(claims.get(PARENT_TOKEN_ID));
  }

  @Test
  void renewTest() {
    UserStub user =
        UserStub.builder()
            .id(1L)
            .email(RandomStringUtils.secure().nextAlphabetic(5, 10) + "@frachtwerk.de")
            .firstName(RandomStringUtils.secure().nextAlphabetic(5, 10))
            .lastName(RandomStringUtils.secure().nextAlphabetic(5, 10))
            .locale(Locale.GERMAN)
            .build();
    SecretKey secretKey = Jwts.SIG.HS512.key().build();
    LocalDateTime now = LocalDateTime.now();
    SessionToken sessionToken =
        SessionToken.builder()
            .id(UUID.randomUUID())
            .key(secretKey)
            .username(user.getUsername())
            .type(SessionTokenType.REFRESH)
            .issuedAt(Date.from(now.minusDays(1).toInstant(ZoneOffset.UTC)))
            .expiration(Date.from(now.plusDays(1).toInstant(ZoneOffset.UTC)))
            .userAgent("test")
            .build();
    String token =
        Jwts.builder()
            .header()
            .keyId(sessionToken.getId().toString())
            .type(sessionToken.getType().name())
            .and()
            .subject(sessionToken.getUsername())
            .issuedAt(sessionToken.getIssuedAt())
            .expiration(sessionToken.getExpiration())
            .issuer(appConfigJwtProperties.getIssuer())
            .signWith(sessionToken.getKey())
            .compact();

    when(sessionTokenKeyLocator.locate(any(ProtectedHeader.class))).thenReturn(secretKey);
    when(sessionTokenRepository.getReferenceById(sessionToken.getId())).thenReturn(sessionToken);
    when(sessionTokenRepository.save(any(SessionToken.class)))
        .thenAnswer(invocation -> {
          SessionToken sessionToken1 = invocation.getArgument(0);
          sessionToken1.setId(UUID.randomUUID());
          return sessionToken1;
        });
    when(userService.loadUserByUsername(user.getUsername())).thenReturn(user);
    when(sessionTokenRepository.findAllByParentToken(sessionToken))
        .thenReturn(
            List.of(
                SessionToken.builder()
                    .id(UUID.randomUUID())
                    .expiration(
                        Date.from(LocalDateTime.now().plusHours(1).toInstant(ZoneOffset.UTC)))
                    .build()));

    String renewed = jwtTokenService.renew(token, "test");

    assertNotEquals(renewed, token);

    verify(userService, times(1)).loadUserByUsername(user.getUsername());
    verify(sessionTokenKeyLocator, times(2)).locate(any(ProtectedHeader.class));
    verify(sessionTokenRepository, times(2)).getReferenceById(any(UUID.class));
    verify(sessionTokenRepository, times(2)).save(any(SessionToken.class));
    verify(sessionTokenRepository, times(1)).findAllByParentToken(any(SessionToken.class));
    verifyNoMoreInteractions(sessionTokenKeyLocator);
    verifyNoMoreInteractions(sessionTokenRepository);
  }

  @Test
  void renewFailTest() {
    UserStub user =
        UserStub.builder()
            .id(1L)
            .email(RandomStringUtils.secure().nextAlphabetic(5, 10) + "@frachtwerk.de")
            .firstName(RandomStringUtils.secure().nextAlphabetic(5, 10))
            .lastName(RandomStringUtils.secure().nextAlphabetic(5, 10))
            .locale(Locale.GERMAN)
            .build();
    SecretKey secretKey = Jwts.SIG.HS512.key().build();
    LocalDateTime now = LocalDateTime.now();
    SessionToken sessionToken =
        SessionToken.builder()
            .id(UUID.randomUUID())
            .key(secretKey)
            .username(user.getUsername())
            .type(SessionTokenType.ACCESS)
            .issuedAt(Date.from(now.minusDays(1).toInstant(ZoneOffset.UTC)))
            .expiration(Date.from(now.plusDays(1).toInstant(ZoneOffset.UTC)))
            .userAgent("test")
            .build();
    String token =
        Jwts.builder()
            .header()
            .keyId(sessionToken.getId().toString())
            .type(sessionToken.getType().name())
            .and()
            .subject(sessionToken.getUsername())
            .issuedAt(sessionToken.getIssuedAt())
            .expiration(sessionToken.getExpiration())
            .issuer(appConfigJwtProperties.getIssuer())
            .claim(CLAIM_FIRST_NAME, user.getFirstName())
            .claim(CLAIM_LAST_NAME, user.getLastName())
            .claim(CLAIM_UID, user.getId())
            .claim(CLAIM_LOCALE, user.getLocale().toString())
            .signWith(sessionToken.getKey())
            .compact();

    when(sessionTokenKeyLocator.locate(any(ProtectedHeader.class))).thenReturn(secretKey);
    when(sessionTokenRepository.getReferenceById(sessionToken.getId())).thenReturn(sessionToken);
    when(userService.loadUserByUsername(user.getUsername())).thenReturn(user);

    String message =
        assertThrows(InvalidInputException.class, () -> jwtTokenService.renew(token, "test"))
            .getMessage();
    assertEquals("Session token is not a refresh token", message);

    verify(userService, times(1)).loadUserByUsername(user.getUsername());
    verify(sessionTokenKeyLocator, times(1)).locate(any(ProtectedHeader.class));
    verify(sessionTokenRepository, times(1)).getReferenceById(any(UUID.class));
    verifyNoMoreInteractions(sessionTokenKeyLocator);
    verifyNoMoreInteractions(sessionTokenRepository);
  }

  @Test
  void getTokensTest() {
    assertDoesNotThrow(() -> jwtTokenService.getTokens("test@example.com"));
    verify(sessionTokenRepository, times(1))
        .findAllByUsernameAndType("test@example.com", SessionTokenType.REFRESH);
    verifyNoMoreInteractions(sessionTokenRepository);
  }

  @Test
  void deleteTokenTest() {
    SessionToken sessionToken =
        SessionToken.builder()
            .id(UUID.randomUUID())
            .key(mock(SecretKey.class))
            .username("test@example.com")
            .type(SessionTokenType.REFRESH)
            .issuedAt(new Date())
            .expiration(new Date())
            .userAgent("test")
            .accessTokens(List.of(SessionToken.builder().id(UUID.randomUUID()).build()))
            .build();

    when(sessionTokenRepository.getReferenceById(sessionToken.getId())).thenReturn(sessionToken);
    when(sessionTokenRepository.findAllByParentToken(sessionToken))
        .thenReturn(sessionToken.getAccessTokens());

    assertDoesNotThrow(
        () -> jwtTokenService.deleteToken(sessionToken.getUsername(), sessionToken.getId()));
    verify(sessionTokenRepository, times(1)).getReferenceById(sessionToken.getId());
    verify(sessionTokenRepository, times(1)).findAllByParentToken(sessionToken);
    verify(sessionTokenRepository, times(1)).deleteAll(sessionToken.getAccessTokens());
    verify(sessionTokenRepository, times(1)).delete(sessionToken);
    verifyNoMoreInteractions(sessionTokenRepository);
  }

  @Test
  void deleteTokenFailTest() {
    UUID uuid = UUID.randomUUID();
    SessionToken sessionToken =
        SessionToken.builder()
            .id(uuid)
            .key(mock(SecretKey.class))
            .username("test@example.com")
            .type(SessionTokenType.REFRESH)
            .issuedAt(new Date())
            .expiration(new Date())
            .userAgent("test")
            .accessTokens(List.of(SessionToken.builder().id(UUID.randomUUID()).build()))
            .build();

    when(sessionTokenRepository.getReferenceById(uuid)).thenReturn(sessionToken);

    String message =
        Assertions.assertThrows(
                NotAllowedException.class,
                () -> jwtTokenService.deleteToken("other@example.com", uuid))
            .getMessage();
    assertEquals("Session token does not belong to user", message);
    verify(sessionTokenRepository, times(1)).getReferenceById(sessionToken.getId());
    verifyNoMoreInteractions(sessionTokenRepository);
  }

  @Test
  void isAccessTokenValidTrueTest() {
    UserStub user =
        UserStub.builder()
            .id(1L)
            .email(RandomStringUtils.secure().nextAlphanumeric(5, 10) + "@frachtwerk.de")
            .firstName(RandomStringUtils.secure().nextAlphanumeric(5, 10))
            .lastName(RandomStringUtils.secure().nextAlphanumeric(5, 10))
            .locale(Locale.GERMAN)
            .build();
    SecretKey secretKey = Jwts.SIG.HS512.key().build();
    LocalDateTime now = LocalDateTime.now();
    SessionToken sessionToken =
        SessionToken.builder()
            .id(UUID.randomUUID())
            .key(secretKey)
            .username(user.getUsername())
            .type(SessionTokenType.REFRESH)
            .issuedAt(Date.from(now.minusDays(1).toInstant(ZoneOffset.UTC)))
            .expiration(Date.from(now.plusDays(1).toInstant(ZoneOffset.UTC)))
            .userAgent("test")
            .build();
    String refreshToken =
        Jwts.builder()
            .header()
            .keyId(sessionToken.getId().toString())
            .type(sessionToken.getType().name())
            .and()
            .subject(sessionToken.getUsername())
            .issuedAt(sessionToken.getIssuedAt())
            .expiration(sessionToken.getExpiration())
            .issuer(appConfigJwtProperties.getIssuer())
            .signWith(sessionToken.getKey())
            .compact();
    final SessionToken[] accessSessionToken = new SessionToken[1];

    when(sessionTokenKeyLocator.locate(any(ProtectedHeader.class))).thenReturn(secretKey);
    when(sessionTokenRepository.getReferenceById(sessionToken.getId())).thenReturn(sessionToken);
    when(sessionTokenRepository.findAllByParentToken(sessionToken)).thenReturn(List.of());
    when(sessionTokenRepository.save(any(SessionToken.class)))
        .thenAnswer(invocation -> {
          accessSessionToken[0] = invocation.getArgument(0);
          accessSessionToken[0].setId(UUID.randomUUID());
          return accessSessionToken[0];
        });

    String accessToken =
        jwtTokenService.createToken(
            user.toEssenciumUserDetails(), SessionTokenType.ACCESS, null, refreshToken, null);

    when(sessionTokenKeyLocator.locate(any(ProtectedHeader.class)))
        .thenReturn(secretKey)
        .thenReturn(accessSessionToken[0].getKey());
    when(sessionTokenRepository.getReferenceById(accessSessionToken[0].getId()))
        .thenReturn(accessSessionToken[0]);

    assertTrue(jwtTokenService.isAccessTokenValid(refreshToken, accessToken));
  }

  @Test
  void isAccessTokenValidFalseTest() {
    UserStub user =
        UserStub.builder()
            .id(1L)
            .email(RandomStringUtils.secure().nextAlphabetic(5, 10) + "@frachtwerk.de")
            .firstName(RandomStringUtils.secure().nextAlphabetic(5, 10))
            .lastName(RandomStringUtils.secure().nextAlphabetic(5, 10))
            .locale(Locale.GERMAN)
            .build();
    SecretKey secretKey = Jwts.SIG.HS512.key().build();
    LocalDateTime now = LocalDateTime.now();
    SessionToken sessionToken =
        SessionToken.builder()
            .id(UUID.randomUUID())
            .key(secretKey)
            .username(user.getUsername())
            .type(SessionTokenType.REFRESH)
            .issuedAt(Date.from(now.minusDays(1).toInstant(ZoneOffset.UTC)))
            .expiration(Date.from(now.plusDays(1).toInstant(ZoneOffset.UTC)))
            .userAgent("test")
            .build();
    SessionToken otherSessionToken =
        SessionToken.builder()
            .id(UUID.randomUUID())
            .key(secretKey)
            .username(user.getUsername())
            .type(SessionTokenType.REFRESH)
            .issuedAt(Date.from(now.minusDays(1).toInstant(ZoneOffset.UTC)))
            .expiration(Date.from(now.plusDays(1).toInstant(ZoneOffset.UTC)))
            .userAgent("test")
            .build();
    String refreshToken =
        Jwts.builder()
            .header()
            .keyId(sessionToken.getId().toString())
            .type(sessionToken.getType().name())
            .and()
            .subject(sessionToken.getUsername())
            .issuedAt(sessionToken.getIssuedAt())
            .expiration(sessionToken.getExpiration())
            .issuer(appConfigJwtProperties.getIssuer())
            .signWith(sessionToken.getKey())
            .compact();
    final SessionToken[] accessSessionToken = new SessionToken[1];

    when(sessionTokenKeyLocator.locate(any(ProtectedHeader.class))).thenReturn(secretKey);
    when(sessionTokenRepository.getReferenceById(sessionToken.getId())).thenReturn(sessionToken);
    when(sessionTokenRepository.findAllByParentToken(sessionToken)).thenReturn(List.of());
    when(sessionTokenRepository.save(any(SessionToken.class)))
        .thenAnswer(invocation -> {
          accessSessionToken[0] = invocation.getArgument(0);
          accessSessionToken[0].setId(UUID.randomUUID());
          accessSessionToken[0].setParentToken(otherSessionToken);
          return accessSessionToken[0];
        });

    String accessToken =
        jwtTokenService.createToken(
            user.toEssenciumUserDetails(), SessionTokenType.ACCESS, null, refreshToken, null);

    when(sessionTokenKeyLocator.locate(any(ProtectedHeader.class)))
        .thenReturn(secretKey)
        .thenReturn(accessSessionToken[0].getKey());
    when(sessionTokenRepository.getReferenceById(accessSessionToken[0].getId()))
        .thenReturn(accessSessionToken[0]);

    assertFalse(jwtTokenService.isAccessTokenValid(refreshToken, accessToken));
  }

  @Test
  void isAccessTokenValidNoKeyPersistent() {
    UserStub user =
        UserStub.builder()
            .id(1L)
            .email(RandomStringUtils.secure().nextAlphabetic(5, 10) + "@frachtwerk.de")
            .firstName(RandomStringUtils.secure().nextAlphabetic(5, 10))
            .lastName(RandomStringUtils.secure().nextAlphabetic(5, 10))
            .locale(Locale.GERMAN)
            .build();
    SecretKey secretKey = Jwts.SIG.HS512.key().build();
    LocalDateTime now = LocalDateTime.now();
    SessionToken sessionToken =
        SessionToken.builder()
            .id(UUID.randomUUID())
            .key(secretKey)
            .username(user.getUsername())
            .type(SessionTokenType.REFRESH)
            .issuedAt(Date.from(now.minusDays(1).toInstant(ZoneOffset.UTC)))
            .expiration(Date.from(now.plusDays(1).toInstant(ZoneOffset.UTC)))
            .userAgent("test")
            .build();
    String refreshToken =
        Jwts.builder()
            .header()
            .keyId(sessionToken.getId().toString())
            .type(sessionToken.getType().name())
            .and()
            .subject(sessionToken.getUsername())
            .issuedAt(sessionToken.getIssuedAt())
            .expiration(sessionToken.getExpiration())
            .issuer(appConfigJwtProperties.getIssuer())
            .signWith(sessionToken.getKey())
            .compact();
    final SecretKey[] accessTokenSecretKey = new SecretKey[1];

    when(sessionTokenKeyLocator.locate(any(ProtectedHeader.class))).thenReturn(secretKey);
    when(sessionTokenRepository.getReferenceById(sessionToken.getId())).thenReturn(sessionToken);
    when(sessionTokenRepository.findAllByParentToken(sessionToken)).thenReturn(List.of());
    when(sessionTokenRepository.save(any(SessionToken.class)))
        .thenAnswer(invocation -> {
          SessionToken argument = invocation.getArgument(0);
          argument.setId(UUID.randomUUID());
          accessTokenSecretKey[0] = argument.getKey();
          return argument;
        });

    String accessToken =
        jwtTokenService.createToken(
            user.toEssenciumUserDetails(), SessionTokenType.ACCESS, null, refreshToken, null);

    when(sessionTokenKeyLocator.locate(any(ProtectedHeader.class)))
        .thenReturn(secretKey)
        .thenReturn(accessTokenSecretKey[0]);
    when(sessionTokenRepository.getReferenceById(any())).thenReturn(null);

    assertFalse(jwtTokenService.isAccessTokenValid(refreshToken, accessToken));
  }

  @Nested
  @DisplayName("Logout Tests")
  class LogoutTests {
    @Test
    @DisplayName("Null authorizationHeader does not throw an exception")
    void logoutWithNullAuthorizationHeader() {
      assertThrows(
          AuthenticationCredentialsNotFoundException.class,
          () ->
              jwtTokenService.logout(
                  null,
                  URI.create("http://localhost"),
                  mock(OAuth2ClientRegistrationProperties.class),
                  mock(HttpServletResponse.class)));
    }

    @Test
    @DisplayName("Logout with null redirect URI should not throw an exception and return 204")
    void logoutWithNullRedirectUri() {
      SecretKey secretKey = Jwts.SIG.HS512.key().build();
      UserStub user =
          UserStub.builder()
              .id(1L)
              .email(RandomStringUtils.secure().nextAlphabetic(5, 10) + "@frachtwerk.de")
              .firstName(RandomStringUtils.secure().nextAlphabetic(5, 10))
              .lastName(RandomStringUtils.secure().nextAlphabetic(5, 10))
              .build();
      SessionToken sessionToken =
          SessionToken.builder()
              .id(UUID.randomUUID())
              .key(secretKey)
              .username(user.getUsername())
              .type(SessionTokenType.ACCESS)
              .build();
      String token =
          Jwts.builder()
              .header()
              .keyId(String.valueOf(sessionToken.getId()))
              .type(SessionTokenType.ACCESS.name())
              .and()
              .issuer(appConfigJwtProperties.getIssuer())
              .subject(user.getUsername())
              .signWith(secretKey)
              .claim(CLAIM_UID, 42L)
              .compact();
      when(sessionTokenKeyLocator.locate(any())).thenReturn(secretKey);
      when(sessionTokenRepository.getReferenceById(sessionToken.getId())).thenReturn(sessionToken);
      when(userService.loadUserByUsername(any())).thenReturn(user);

      HttpServletResponse response = mock(HttpServletResponse.class);

      assertDoesNotThrow(() ->
          jwtTokenService.logout(
              "Bearer " + token, null, mock(OAuth2ClientRegistrationProperties.class), response));
      verify(response).setStatus(HttpServletResponse.SC_NO_CONTENT);
    }

    @Test
    @DisplayName("Logout of an OAuth2 user without client registration uses the given redirect URI")
    void logoutWithoutClientRegistration() throws IOException {
      SecretKey secretKey = Jwts.SIG.HS512.key().build();
      UserStub user =
          UserStub.builder()
              .id(1L)
              .email(RandomStringUtils.secure().nextAlphabetic(5, 10) + "@frachtwerk.de")
              .firstName(RandomStringUtils.secure().nextAlphabetic(5, 10))
              .lastName(RandomStringUtils.secure().nextAlphabetic(5, 10))
              .source("unknown")
              .build();
      SessionToken sessionToken =
          SessionToken.builder()
              .id(UUID.randomUUID())
              .key(secretKey)
              .username(user.getUsername())
              .type(SessionTokenType.ACCESS)
              .build();
      String token =
          Jwts.builder()
              .header()
              .keyId(String.valueOf(sessionToken.getId()))
              .type(SessionTokenType.ACCESS.name())
              .and()
              .issuer(appConfigJwtProperties.getIssuer())
              .subject(user.getUsername())
              .signWith(secretKey)
              .claim(CLAIM_UID, 42L)
              .compact();
      when(sessionTokenKeyLocator.locate(any())).thenReturn(secretKey);
      when(sessionTokenRepository.getReferenceById(sessionToken.getId())).thenReturn(sessionToken);
      when(userService.loadUserByUsername(any())).thenReturn(user);

      HttpServletResponse response = mock(HttpServletResponse.class);

      jwtTokenService.logout(
          "Bearer " + token,
          URI.create("https://localhost/logout"),
          mock(OAuth2ClientRegistrationProperties.class),
          response);

      verify(response).sendRedirect("https://localhost/logout");
    }

    @Test
    @DisplayName("Logout with error on setting redirect URI should not throw an exception")
    void logoutWithInvalidRedirectUri() {
      SecretKey secretKey = Jwts.SIG.HS512.key().build();
      UserStub user =
          UserStub.builder()
              .id(1L)
              .email(RandomStringUtils.secure().nextAlphabetic(5, 10) + "@frachtwerk.de")
              .firstName(RandomStringUtils.secure().nextAlphabetic(5, 10))
              .lastName(RandomStringUtils.secure().nextAlphabetic(5, 10))
              .build();
      SessionToken sessionToken =
          SessionToken.builder()
              .id(UUID.randomUUID())
              .key(secretKey)
              .username(user.getUsername())
              .type(SessionTokenType.ACCESS)
              .build();
      String token =
          Jwts.builder()
              .header()
              .keyId(String.valueOf(sessionToken.getId()))
              .type(SessionTokenType.ACCESS.name())
              .and()
              .issuer(appConfigJwtProperties.getIssuer())
              .subject(user.getUsername())
              .signWith(secretKey)
              .claim(CLAIM_UID, 42L)
              .compact();
      when(sessionTokenKeyLocator.locate(any())).thenReturn(secretKey);
      when(sessionTokenRepository.getReferenceById(sessionToken.getId())).thenReturn(sessionToken);
      when(userService.loadUserByUsername(any())).thenReturn(user);

      HttpServletResponse response = mock(HttpServletResponse.class);

      // Simulate an error when setting the redirect URI

      try {
        doThrow(new IOException("Invalid redirect URI")).when(response).sendRedirect(anyString());
      } catch (IOException e) {
        fail();
      }

      assertDoesNotThrow(() ->
          jwtTokenService.logout(
              "Bearer " + token,
              URI.create("http://localhost"),
              mock(OAuth2ClientRegistrationProperties.class),
              response));
      verify(response).setStatus(HttpServletResponse.SC_NO_CONTENT);
    }

    @Test
    @DisplayName("Calling logout should delete the session token")
    void logoutDeletesSessionToken() throws IOException {
      SecretKey secretKey = Jwts.SIG.HS512.key().build();
      UserStub user =
          UserStub.builder()
              .id(1L)
              .email(RandomStringUtils.secure().nextAlphabetic(5, 10) + "@frachtwerk.de")
              .firstName(RandomStringUtils.secure().nextAlphabetic(5, 10))
              .lastName(RandomStringUtils.secure().nextAlphabetic(5, 10))
              .build();
      SessionToken refreshToken =
          SessionToken.builder()
              .id(UUID.randomUUID())
              .key(secretKey)
              .username(user.getUsername())
              .type(SessionTokenType.REFRESH)
              .build();
      SessionToken sessionToken =
          SessionToken.builder()
              .id(UUID.randomUUID())
              .key(secretKey)
              .username(user.getUsername())
              .type(SessionTokenType.ACCESS)
              .parentToken(refreshToken)
              .build();
      String token =
          Jwts.builder()
              .header()
              .keyId(String.valueOf(sessionToken.getId()))
              .type(SessionTokenType.ACCESS.name())
              .and()
              .issuer(appConfigJwtProperties.getIssuer())
              .subject(user.getUsername())
              .signWith(secretKey)
              .claim(CLAIM_UID, 42L)
              .compact();
      HttpServletResponse response = mock(HttpServletResponse.class);

      when(sessionTokenKeyLocator.locate(any())).thenReturn(secretKey);
      when(sessionTokenRepository.getReferenceById(refreshToken.getId())).thenReturn(refreshToken);
      when(sessionTokenRepository.getReferenceById(sessionToken.getId())).thenReturn(sessionToken);
      when(userService.loadUserByUsername(any())).thenReturn(user);

      assertDoesNotThrow(() ->
          jwtTokenService.logout(
              "Bearer " + token,
              URI.create("http://localhost"),
              mock(OAuth2ClientRegistrationProperties.class),
              response));

      // 1. getRequestingToken
      // 2. deleteToken
      verify(sessionTokenRepository, times(2)).getReferenceById(any());
      verify(userService, times(1)).loadUserByUsername(any());
      verify(sessionTokenRepository, times(1)).delete(refreshToken);
      verify(response, times(1)).sendRedirect("http://localhost");
    }

    @Test
    @DisplayName(
        "Logout of an oauth user should delete the session token and redirect to the logout URL")
    void logoutOauthUser() throws IOException {
      SecretKey secretKey = Jwts.SIG.HS512.key().build();
      UserStub user =
          UserStub.builder()
              .id(1L)
              .email(RandomStringUtils.secure().nextAlphabetic(5, 10) + "@frachtwerk.de")
              .firstName(RandomStringUtils.secure().nextAlphabetic(5, 10))
              .lastName(RandomStringUtils.secure().nextAlphabetic(5, 10))
              .source("oauth2")
              .build();
      SessionToken sessionToken =
          SessionToken.builder()
              .id(UUID.randomUUID())
              .key(secretKey)
              .username(user.getUsername())
              .type(SessionTokenType.ACCESS)
              .build();
      String token =
          Jwts.builder()
              .header()
              .keyId(String.valueOf(sessionToken.getId()))
              .type(SessionTokenType.ACCESS.name())
              .and()
              .issuer(appConfigJwtProperties.getIssuer())
              .subject(user.getUsername())
              .signWith(secretKey)
              .claim(CLAIM_UID, 42L)
              .compact();
      HttpServletResponse response = mock(HttpServletResponse.class);
      OAuth2ClientRegistrationProperties oAuth2ClientRegistrationProperties =
          mock(OAuth2ClientRegistrationProperties.class);
      OAuth2ClientRegistrationProperties.Registration clientRegistration =
          mock(OAuth2ClientRegistrationProperties.Registration.class);
      OAuth2ClientRegistrationProperties.ClientProvider clientProvider =
          mock(OAuth2ClientRegistrationProperties.ClientProvider.class);

      when(sessionTokenKeyLocator.locate(any())).thenReturn(secretKey);
      when(sessionTokenRepository.getReferenceById(sessionToken.getId())).thenReturn(sessionToken);
      when(userService.loadUserByUsername(any())).thenReturn(user);
      when(oAuth2ClientRegistrationProperties.getRegistration())
          .thenReturn(Map.of("oauth2", clientRegistration));
      when(clientRegistration.getProvider()).thenReturn("oauth2-provider");
      when(oAuth2ClientRegistrationProperties.getProvider())
          .thenReturn(Map.of("oauth2-provider", clientProvider));
      when(clientProvider.getLogoutUri()).thenReturn("http://auth-provider/logout");

      assertDoesNotThrow(() ->
          jwtTokenService.logout(
              "Bearer " + token,
              URI.create("http://localhost"),
              oAuth2ClientRegistrationProperties,
              response));

      // 1. getRequestingToken
      // 2. deleteToken
      verify(sessionTokenRepository, times(2)).getReferenceById(any());
      verify(userService, times(1)).loadUserByUsername(any());
      verify(sessionTokenRepository, times(1)).delete(sessionToken);
      verify(response, times(1)).sendRedirect("http://auth-provider/logout");
    }
  }

  @Nested
  @DisplayName("Redirect Helper Tests")
  class RedirectHelperTests {

    private boolean invokeIsSafeRedirectUri(URI redirectUri) {
      try {
        Method method = JwtTokenService.class.getDeclaredMethod("isSafeRedirectUri", URI.class);
        method.setAccessible(true);
        return (boolean) method.invoke(null, redirectUri);
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    }

    private void invokeCreateRedirectOnLogout(URI redirectUri, HttpServletResponse response) {
      try {
        Method method =
            JwtTokenService.class.getDeclaredMethod(
                "createRedirectOnLogout", URI.class, HttpServletResponse.class);
        method.setAccessible(true);
        method.invoke(null, redirectUri, response);
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    }

    @Test
    @DisplayName("isSafeRedirectUri should return true for relative URIs")
    void isSafeRedirectUriRelativeUriReturnsTrue() {
      assertTrue(invokeIsSafeRedirectUri(URI.create("/app/logout")));
    }

    @Test
    @DisplayName("isSafeRedirectUri should return false for scheme-relative URIs")
    void isSafeRedirectUriSchemeRelativeReturnsFalse() {
      assertFalse(invokeIsSafeRedirectUri(URI.create("//example.com/path")));
    }

    @Test
    @DisplayName("isSafeRedirectUri should return true for valid HTTP/HTTPS URIs")
    void isSafeRedirectUriHttpAndHttpsWithHostReturnsTrue() {
      assertTrue(invokeIsSafeRedirectUri(URI.create("http://localhost:8080/path")));
      assertTrue(invokeIsSafeRedirectUri(URI.create("HTTPS://example.com/path")));
    }

    @Test
    @DisplayName("isSafeRedirectUri should return false for unsupported schemes")
    void isSafeRedirectUriUnsupportedSchemeReturnsFalse() {
      assertFalse(invokeIsSafeRedirectUri(URI.create("javascript:alert(1)")));
      assertFalse(invokeIsSafeRedirectUri(URI.create("mailto:test@example.com")));
    }

    @Test
    @DisplayName("isSafeRedirectUri should return false when URI contains user info or fragment")
    void isSafeRedirectUriWithUserInfoOrFragmentReturnsFalse() {
      assertFalse(invokeIsSafeRedirectUri(URI.create("https://user:pass@example.com/path")));
      assertFalse(invokeIsSafeRedirectUri(URI.create("https://example.com/path#fragment")));
    }

    @Test
    @DisplayName("isSafeRedirectUri should return false when host is missing for absolute URI")
    void isSafeRedirectUriAbsoluteWithoutHostReturnsFalse() {
      assertFalse(invokeIsSafeRedirectUri(URI.create("https:///path")));
    }

    @Test
    @DisplayName("createRedirectOnLogout should send redirect for safe URI")
    void createRedirectOnLogoutSafeUriTriggersRedirect() throws IOException {
      HttpServletResponse response = mock(HttpServletResponse.class);

      invokeCreateRedirectOnLogout(URI.create("https://localhost/logout"), response);

      verify(response).sendRedirect("https://localhost/logout");
      verify(response, never()).setStatus(HttpServletResponse.SC_NO_CONTENT);
    }

    @Test
    @DisplayName("createRedirectOnLogout should set 204 for null URI")
    void createRedirectOnLogoutNullUriSetsNoContent() throws IOException {
      HttpServletResponse response = mock(HttpServletResponse.class);

      invokeCreateRedirectOnLogout(null, response);

      verify(response).setStatus(HttpServletResponse.SC_NO_CONTENT);
      verify(response, never()).sendRedirect(anyString());
    }

    @Test
    @DisplayName("createRedirectOnLogout should set 204 for unsafe URI")
    void createRedirectOnLogoutUnsafeUriSetsNoContent() throws IOException {
      HttpServletResponse response = mock(HttpServletResponse.class);

      invokeCreateRedirectOnLogout(URI.create("javascript:alert(1)"), response);

      verify(response).setStatus(HttpServletResponse.SC_NO_CONTENT);
      verify(response, never()).sendRedirect(anyString());
    }

    @Test
    @DisplayName("createRedirectOnLogout should set 204 when redirect throws IOException")
    void createRedirectOnLogoutIOExceptionSetsNoContent() throws IOException {
      HttpServletResponse response = mock(HttpServletResponse.class);
      doThrow(new IOException("redirect failed")).when(response).sendRedirect(anyString());

      invokeCreateRedirectOnLogout(URI.create("http://localhost/logout"), response);

      verify(response).sendRedirect("http://localhost/logout");
      verify(response).setStatus(HttpServletResponse.SC_NO_CONTENT);
    }
  }

  @Test
  void deleteAllByUsernameEqualsIgnoreCaseTest() {
    String username = "Test@Example.Com";

    assertDoesNotThrow(() -> jwtTokenService.deleteAllByUsernameEqualsIgnoreCase(username));

    verify(sessionTokenRepository, times(1))
        .deleteAllByUsernameEqualsIgnoreCaseAndType(username, SessionTokenType.ACCESS);
    verify(sessionTokenRepository, times(1))
        .deleteAllByUsernameEqualsIgnoreCaseAndType(username, SessionTokenType.REFRESH);
    verify(sessionTokenRepository, times(1))
        .deleteAllByUsernameEqualsIgnoreCaseAndType(username, SessionTokenType.API);
    verifyNoMoreInteractions(sessionTokenRepository);
  }

  @Test
  void loginTestWithEmailVerification() {
    UserStub user =
        UserStub.builder()
            .id(1L)
            .email("test@frachtwerk.de")
            .firstName("John")
            .lastName("Doe")
            .locale(Locale.GERMAN)
            .build();

    ArgumentCaptor<TokenRepresentation> tokenCaptor =
        ArgumentCaptor.forClass(TokenRepresentation.class);

    when(sessionTokenRepository.save(any(SessionToken.class)))
        .thenAnswer(invocation -> {
          SessionToken sessionToken = invocation.getArgument(0);
          sessionToken.setId(UUID.randomUUID());
          return sessionToken;
        });

    String token = jwtTokenService.login(user.toEssenciumUserDetails(), "Mozilla/5.0");

    verify(userMailService, times(1))
        .sendLoginMail(eq("test@frachtwerk.de"), tokenCaptor.capture(), eq(Locale.GERMAN));

    TokenRepresentation capturedToken = tokenCaptor.getValue();
    assertNotNull(capturedToken.getId());
    assertEquals(SessionTokenType.REFRESH, capturedToken.getType());
    assertNotNull(capturedToken.getIssuedAt());
    assertNotNull(capturedToken.getExpiration());
    assertEquals("Mozilla/5.0", capturedToken.getUserAgent());

    assertNotNull(token);
  }

  @Test
  void createTokenWithInvalidationOfExistingAccessTokensTest() {
    UserStub user =
        UserStub.builder()
            .id(1L)
            .email("test@frachtwerk.de")
            .firstName("John")
            .lastName("Doe")
            .locale(Locale.GERMAN)
            .build();

    SecretKey secretKey = Jwts.SIG.HS512.key().build();
    LocalDateTime now = LocalDateTime.now();

    SessionToken refreshToken =
        SessionToken.builder()
            .id(UUID.randomUUID())
            .key(secretKey)
            .username(user.getUsername())
            .type(SessionTokenType.REFRESH)
            .issuedAt(Date.from(now.minusDays(1).toInstant(ZoneOffset.UTC)))
            .expiration(Date.from(now.plusDays(1).toInstant(ZoneOffset.UTC)))
            .userAgent("test")
            .build();

    SessionToken existingAccessToken =
        SessionToken.builder()
            .id(UUID.randomUUID())
            .key(Jwts.SIG.HS512.key().build())
            .username(user.getUsername())
            .type(SessionTokenType.ACCESS)
            .issuedAt(Date.from(now.minusHours(1).toInstant(ZoneOffset.UTC)))
            .expiration(Date.from(now.plusHours(1).toInstant(ZoneOffset.UTC)))
            .userAgent("test")
            .parentToken(refreshToken)
            .build();

    String bearerToken =
        Jwts.builder()
            .header()
            .keyId(refreshToken.getId().toString())
            .type(refreshToken.getType().name())
            .and()
            .subject(refreshToken.getUsername())
            .issuedAt(refreshToken.getIssuedAt())
            .expiration(refreshToken.getExpiration())
            .issuer(appConfigJwtProperties.getIssuer())
            .signWith(refreshToken.getKey())
            .compact();

    when(sessionTokenKeyLocator.locate(any(ProtectedHeader.class))).thenReturn(secretKey);
    when(sessionTokenRepository.getReferenceById(refreshToken.getId())).thenReturn(refreshToken);
    when(sessionTokenRepository.findAllByParentToken(refreshToken))
        .thenReturn(List.of(existingAccessToken));
    when(sessionTokenRepository.save(any(SessionToken.class)))
        .thenAnswer(invocation -> {
          SessionToken sessionToken = invocation.getArgument(0);
          sessionToken.setId(UUID.randomUUID());
          return sessionToken;
        });

    String token =
        jwtTokenService.createToken(
            user.toEssenciumUserDetails(), SessionTokenType.ACCESS, "test", bearerToken, null);

    // Verify that existing access token was invalidated (expiration set to now)
    verify(sessionTokenRepository, times(2))
        .save(any(SessionToken.class)); // once for invalidation, once for new token
    assertNotNull(token);
    assertTrue(
        Pattern.matches("^([a-zA-Z0-9_=]+)\\.([a-zA-Z0-9_=]+)\\.([a-zA-Z0-9_\\-+/=]*)", token));
  }

  @Test
  void verifyTokenWithAdditionalClaimsTest() {
    UserStub user =
        UserStub.builder()
            .id(1L)
            .email("test@frachtwerk.de")
            .firstName("John")
            .lastName("Doe")
            .locale(Locale.GERMAN)
            .build();

    final SessionToken[] sessionToken = {null};

    when(sessionTokenRepository.save(any(SessionToken.class)))
        .thenAnswer(invocation -> {
          sessionToken[0] = invocation.getArgument(0);
          sessionToken[0].setId(UUID.randomUUID());
          return sessionToken[0];
        });
    String token =
        jwtTokenService.createToken(
            user.toEssenciumUserDetails(), SessionTokenType.ACCESS, "test", null, null);

    when(sessionTokenKeyLocator.locate(any(ProtectedHeader.class)))
        .thenReturn(sessionToken[0].getKey());

    Claims claims = jwtTokenService.verifyToken(token).getPayload();

    assertThat(claims.get("custom_claim", String.class), Matchers.is("test_value"));
    assertThat(claims.get("locale", String.class), Matchers.is("de"));
  }
}
