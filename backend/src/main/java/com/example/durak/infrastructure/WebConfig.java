package com.example.durak.infrastructure;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

import java.io.IOException;
import java.util.Locale;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private static final String BASE_PREFIX = "durak/";

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/")
                .resourceChain(true)
                .addResolver(new PathResourceResolver() {
                    @Override
                    protected Resource getResource(
                            String resourcePath,
                            Resource location
                    ) throws IOException {
                        Resource requested = location.createRelative(resourcePath);
                        if (requested.exists() && requested.isReadable()) {
                            return requested;
                        }

                        // Support direct access when frontend is built with Vite base '/durak/'
                        // as well as reverse-proxy setups that strip the '/durak/' prefix.
                        String effectivePath = resourcePath.startsWith(BASE_PREFIX)
                                ? resourcePath.substring(BASE_PREFIX.length())
                                : resourcePath;

                        if (!effectivePath.equals(resourcePath) && !effectivePath.isEmpty()) {
                            Resource stripped = location.createRelative(effectivePath);
                            if (stripped.exists() && stripped.isReadable()) {
                                return stripped;
                            }
                        }

                        // Never fall back to index.html for API, WebSocket, or missing static assets.
                        if (effectivePath.startsWith("api/")
                                || effectivePath.startsWith("ws/")
                                || effectivePath.startsWith("assets/")
                                || isStaticAssetPath(effectivePath)) {
                            return null;
                        }

                        Resource index = new ClassPathResource("static/index.html");
                        return index.exists() ? index : null;
                    }
                });
    }

    private static boolean isStaticAssetPath(String path) {
        int lastSlash = path.lastIndexOf('/');
        int lastDot = path.lastIndexOf('.');
        if (lastDot <= lastSlash || lastDot == path.length() - 1) {
            return false;
        }
        String ext = path.substring(lastDot + 1).toLowerCase(Locale.ROOT);
        return !ext.equals("html") && !ext.equals("htm");
    }
}
