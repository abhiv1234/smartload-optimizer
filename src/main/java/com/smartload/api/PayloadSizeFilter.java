package com.smartload.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartload.config.SmartLoadProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Rejects requests whose declared body size is over the configured limit with a 413,
 * before the body is read or parsed.
 */
@Component
public class PayloadSizeFilter extends OncePerRequestFilter {

    private final long maxBytes;
    private final ObjectMapper mapper;

    public PayloadSizeFilter(SmartLoadProperties properties, ObjectMapper mapper) {
        this.maxBytes = properties.maxPayloadBytes();
        this.mapper = mapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        if (request.getContentLengthLong() > maxBytes) {
            response.setStatus(HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            mapper.writeValue(response.getOutputStream(), ErrorResponse.of(
                    413, "Payload Too Large", "Request body is larger than " + maxBytes + " bytes"));
            return;
        }
        chain.doFilter(request, response);
    }
}
