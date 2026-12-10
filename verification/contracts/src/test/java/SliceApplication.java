import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.Map;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@SpringBootConfiguration
@EnableAutoConfiguration
class SliceApplication { }

@RestController
class OrderController {
    private final OrderService service;
    OrderController(OrderService service) { this.service = service; }
    record Request(@NotBlank String name) { }
    @PostMapping("/api/orders") @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> create(@Valid @RequestBody Request input) { return service.create(input.name()); }
    @GetMapping("/api/orders") Map<String, Object> list() { return Map.of("count", 0); }
}

interface OrderService { Map<String, Object> create(String name); }
