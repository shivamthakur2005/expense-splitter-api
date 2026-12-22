package com.shivam.expensesplitter.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

	private static final String SCHEME = "bearerAuth";

	/** Adds the "Authorize" button to Swagger UI. */
	@Bean
	OpenAPI openApi() {
		return new OpenAPI()
				.info(new Info().title("Expense Splitter API").version("v1")
						.description("The API behind the Expense Splitter website. To try it here: register, log in, "
								+ "then paste the accessToken into Authorize."))
				.components(new Components().addSecuritySchemes(SCHEME,
						new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
				.addSecurityItem(new SecurityRequirement().addList(SCHEME));
	}
}
