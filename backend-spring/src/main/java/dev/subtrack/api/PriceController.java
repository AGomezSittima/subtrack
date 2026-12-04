package dev.subtrack.api;

import dev.subtrack.service.PriceService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/subscriptions/{id}/prices")
class PriceController {

  private final PriceService prices;

  PriceController(PriceService prices) {
    this.prices = prices;
  }

  @GetMapping
  PriceChangeList list(@PathVariable("id") String id) {
    return new PriceChangeList(
        prices.history(PathIds.parse(id)).stream().map(PriceChangeResponse::of).toList());
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  PriceChangeResponse create(
      @PathVariable("id") String id, @Valid @RequestBody PriceChangeCreateRequest body) {
    return PriceChangeResponse.of(prices.add(PathIds.parse(id), body.change()));
  }
}
