package io.github.hamzador.jsondiagnostics.springboot;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.web.servlet.DispatcherServlet;

@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass({DispatcherServlet.class, ObjectMapper.class})
@ConditionalOnProperty(prefix = "jsondiagnostics.spring-mvc", name = "enabled", havingValue = "true")
public class JsonDiagnosticsAutoConfiguration {

    @Bean
    JsonDiagnosticsAdvice jsonDiagnosticsAdvice() {
        return new JsonDiagnosticsAdvice();
    }
}
