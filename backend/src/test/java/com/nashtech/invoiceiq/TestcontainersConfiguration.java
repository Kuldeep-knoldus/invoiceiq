package com.nashtech.invoiceiq;

import com.nashtech.invoiceiq.extraction.application.ModelGateway;
import com.nashtech.invoiceiq.extraction.domain.ExtractedInvoicePayload;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.util.List;
import java.util.TimeZone;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

	static {
		TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
	}

	private static final AtomicReference<Function<ModelGateway.ModelExtractionRequest, ModelGateway.ModelExtractionResponse>>
			MODEL_HANDLER = new AtomicReference<>(defaultHandler());

	public static void setModelHandler(
			Function<ModelGateway.ModelExtractionRequest, ModelGateway.ModelExtractionResponse> handler
	) {
		MODEL_HANDLER.set(handler != null ? handler : defaultHandler());
	}

	public static void resetModelHandler() {
		MODEL_HANDLER.set(defaultHandler());
	}

	private static Function<ModelGateway.ModelExtractionRequest, ModelGateway.ModelExtractionResponse> defaultHandler() {
		return ignored -> new ModelGateway.ModelExtractionResponse(
				"STUB_TEST",
				"stub-test-model",
				new ExtractedInvoicePayload(
						null, null, null, null, null, null, null, null, null, null,
						List.of(), List.of(), List.of(),
						List.of("invoiceNumber", "invoiceDate", "currencyCode", "totalAmount")
				),
				null,
				null
		);
	}

	@Bean
	@ServiceConnection
	PostgreSQLContainer postgresContainer() {
		return new PostgreSQLContainer(DockerImageName.parse("postgres:latest"));
	}

	@Bean
	@Primary
	ModelGateway testModelGateway() {
		return request -> MODEL_HANDLER.get().apply(request);
	}
}
