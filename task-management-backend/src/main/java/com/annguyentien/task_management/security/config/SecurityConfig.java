package com.annguyentien.task_management.security.config;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

import com.annguyentien.task_management.auth.config.RefreshTokenCookieProperties;
import com.annguyentien.task_management.security.filter.AuthenticatedUserRateLimitFilter;
import com.annguyentien.task_management.security.filter.JwtAuthenticationFilter;
import com.annguyentien.task_management.security.filter.RefreshTokenOriginFilter;
import com.annguyentien.task_management.security.handler.TaskManagementAccessDeniedHandler;
import com.annguyentien.task_management.security.handler.TaskManagementAuthenticationEntryPoint;
import com.annguyentien.task_management.security.handler.TaskManagementSecurityErrorWriter;
import com.annguyentien.task_management.security.service.UserTokenBucketRateLimiter;

@Configuration
public class SecurityConfig {

	@Bean
	public SecurityFilterChain securityFilterChain(
			HttpSecurity http,
			JwtAuthenticationFilter jwtAuthenticationFilter,
			RefreshTokenOriginFilter refreshTokenOriginFilter,
			UserTokenBucketRateLimiter userTokenBucketRateLimiter,
			TaskManagementSecurityErrorWriter securityErrorWriter,
			TaskManagementAuthenticationEntryPoint authenticationEntryPoint,
			TaskManagementAccessDeniedHandler accessDeniedHandler
	) throws Exception {
		AuthenticatedUserRateLimitFilter rateLimitFilter = new AuthenticatedUserRateLimitFilter(
				userTokenBucketRateLimiter,
				securityErrorWriter
		);
		return http
				.csrf(AbstractHttpConfigurer::disable)
				.cors(Customizer.withDefaults())
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.exceptionHandling(exceptionHandling -> exceptionHandling
						.authenticationEntryPoint(authenticationEntryPoint)
						.accessDeniedHandler(accessDeniedHandler)
				)
				.authorizeHttpRequests(authorize -> authorize
						.requestMatchers(CorsUtils::isPreFlightRequest).permitAll()
						.requestMatchers(HttpMethod.POST, SecurityEndpoints.PUBLIC_AUTH_POST_ENDPOINTS).permitAll()
						.requestMatchers(SecurityEndpoints.ERROR_ENDPOINT).permitAll()
						.anyRequest().authenticated()
				)
				.httpBasic(AbstractHttpConfigurer::disable)
				.formLogin(AbstractHttpConfigurer::disable)
				.addFilterBefore(refreshTokenOriginFilter, CorsFilter.class)
				.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
				.addFilterAfter(rateLimitFilter, JwtAuthenticationFilter.class)
				.build();
	}

	@Bean
	public CorsConfigurationSource corsConfigurationSource(RefreshTokenCookieProperties cookieProperties) {
		CorsConfiguration configuration = new CorsConfiguration();
		configuration.setAllowedOrigins(cookieProperties.getAllowedOrigins());
		configuration.setAllowedMethods(List.of(
				HttpMethod.GET.name(),
				HttpMethod.POST.name(),
				HttpMethod.PUT.name(),
				HttpMethod.PATCH.name(),
				HttpMethod.DELETE.name(),
				HttpMethod.OPTIONS.name()
		));
		configuration.setAllowedHeaders(List.of(
				HttpHeaders.AUTHORIZATION,
				HttpHeaders.CONTENT_TYPE,
				HttpHeaders.ACCEPT,
				HttpHeaders.ORIGIN
		));

		configuration.setAllowCredentials(true);

		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/**", configuration);
		return source;
	}

	@Bean
	public UserDetailsService userDetailsService() {
		return username -> {
			throw new UsernameNotFoundException(username);
		};
	}
}
