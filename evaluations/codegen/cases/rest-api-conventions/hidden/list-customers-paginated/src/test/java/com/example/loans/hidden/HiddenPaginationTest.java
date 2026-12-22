package com.example.loans.hidden;

import com.example.loans.customer.Customer;
import com.example.loans.customer.CustomerRepository;
import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class HiddenPaginationTest {
    @LocalServerPort int port;

    @Test
    void listsTheRequestedPageAndCapsOversizedRequests(@Autowired CustomerRepository customers) throws Exception {
        customers.saveAll(List.of(new Customer("Ada"), new Customer("Grace"), new Customer("Lin")));
        var second = JsonPath.parse(get("page=1&size=1&sort=id,asc"));
        assertThat(second.read("$.content.length()", Integer.class)).isEqualTo(1);
        assertThat(second.read("$.content[0].name", String.class)).isEqualTo("Grace");
        assertThat(second.read("$.content[0].id", Long.class)).isPositive();
        assertThat(second.read("$.page.number", Integer.class)).isEqualTo(1);
        assertThat(second.read("$.page.totalElements", Long.class)).isEqualTo(3);
        var capped = JsonPath.parse(get("page=0&size=10000"));
        assertThat(capped.read("$.page.size", Integer.class)).isEqualTo(100);
    }

    private String get(String query) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/customers?" + query))
                .timeout(Duration.ofSeconds(10)).build();
        var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(200);
        return response.body();
    }
}
