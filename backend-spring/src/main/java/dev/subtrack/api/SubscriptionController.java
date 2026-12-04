package dev.subtrack.api;

import dev.subtrack.service.SubscriptionFilter;
import dev.subtrack.service.SubscriptionService;
import dev.subtrack.service.SubscriptionSort;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/subscriptions")
class SubscriptionController {

  private final SubscriptionService subscriptions;

  SubscriptionController(SubscriptionService subscriptions) {
    this.subscriptions = subscriptions;
  }

  @GetMapping
  SubscriptionList list(HttpServletRequest request) {
    Map<String, String> query = QueryString.parse(request.getQueryString());
    QueryParameters parameters = new QueryParameters();
    String status = parameters.choice("status", query.get("status"), CodeSet.SUBSCRIPTION_STATUS);
    String category = parameters.choice("category", query.get("category"), CodeSet.CATEGORY);
    boolean archived = parameters.bool("archived", query.get("archived"), false);
    String sort = parameters.choice("sort", query.get("sort"), CodeSet.SUBSCRIPTION_SORT);
    parameters.check();
    SubscriptionFilter filter =
        new SubscriptionFilter(
            status,
            category,
            archived,
            sort == null
                ? SubscriptionSort.NEXT_RENEWAL
                : SubscriptionSort.valueOf(sort.toUpperCase(Locale.ROOT)));
    return new SubscriptionList(
        subscriptions.search(filter).stream().map(SubscriptionResponse::of).toList());
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  SubscriptionResponse create(@Valid @RequestBody SubscriptionCreateRequest body) {
    return SubscriptionResponse.of(subscriptions.create(body.subscription()));
  }

  @GetMapping("/{id}")
  SubscriptionResponse get(@PathVariable("id") String id) {
    return SubscriptionResponse.of(subscriptions.get(PathIds.parse(id)));
  }

  @PatchMapping("/{id}")
  SubscriptionResponse update(
      @PathVariable("id") String id, @Valid @RequestBody SubscriptionUpdateRequest body) {
    return SubscriptionResponse.of(subscriptions.update(PathIds.parse(id), body.changes()));
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void delete(@PathVariable("id") String id) {
    subscriptions.delete(PathIds.parse(id));
  }

  @PostMapping("/{id}/status")
  SubscriptionResponse changeStatus(
      @PathVariable("id") String id, @Valid @RequestBody SubscriptionStatusChangeRequest body) {
    return SubscriptionResponse.of(subscriptions.changeStatus(PathIds.parse(id), body.change()));
  }

  @PostMapping("/{id}/archive")
  SubscriptionResponse archive(@PathVariable("id") String id) {
    return SubscriptionResponse.of(subscriptions.archive(PathIds.parse(id)));
  }

  @PostMapping("/{id}/unarchive")
  SubscriptionResponse unarchive(@PathVariable("id") String id) {
    return SubscriptionResponse.of(subscriptions.unarchive(PathIds.parse(id)));
  }
}
