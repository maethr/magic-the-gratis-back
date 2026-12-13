package com.alolorsus.collector.seguridad;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Toda la API /collector (y la base de cartas /mtgdb) pide sesión salvo entrar, registrarse, consultar la sesión y ver lo compartido. */
@Configuration
public class GuardiaSesion implements WebMvcConfigurer, HandlerInterceptor {

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(this).addPathPatterns("/collector/**", "/mtgdb/**")
				.excludePathPatterns("/collector/sesion", "/collector/sesion/**", "/collector/usuarios/login", "/collector/usuarios/google", "/collector/google/config",
						"/collector/publico/**");
	}

	@Override
	public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws Exception {
		if ("POST".equals(req.getMethod()) && "/collector/usuario".equals(req.getRequestURI())) return true;
		if ("OPTIONS".equals(req.getMethod())) return true;
		if (Sesion.usuario(req.getSession(false)) != null) return true;
		res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
		res.setContentType("application/json");
		res.getWriter().write("{\"mensaje\":\"Inicia sesión para continuar\"}");
		return false;
	}
}
