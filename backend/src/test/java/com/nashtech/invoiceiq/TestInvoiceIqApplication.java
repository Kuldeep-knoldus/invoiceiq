package com.nashtech.invoiceiq;

import org.springframework.boot.SpringApplication;

public class TestInvoiceIqApplication {

	public static void main(String[] args) {
		SpringApplication.from(InvoiceIqApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
