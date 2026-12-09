package com.farmermarket.order;
import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.*;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import java.math.*;
import java.util.List;
@Entity @Table(name="market_orders")
class MarketOrder {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 public Long consumerId;
 public Long cropId;
 @Column(precision=12,scale=2) public BigDecimal quantityKg;
 @Column(precision=14,scale=2) public BigDecimal totalPrice;
 public String status;
}
interface OrderRepository extends JpaRepository<MarketOrder,Long>{
 List<MarketOrder> findByConsumerId(Long consumerId);
}
record OrderRequest(@NotNull Long cropId,@NotNull @DecimalMin("0.01") BigDecimal quantityKg){}
record CropDetails(Long id,Long farmerId,String name,BigDecimal quantityKg,BigDecimal pricePerKg){}
@RestController @RequestMapping("/orders")
public class OrderController {
 private final OrderRepository repo;
 private final KafkaTemplate<String,String> kafka;
 private final RestClient http;
 public OrderController(OrderRepository repo,KafkaTemplate<String,String> kafka,
                        @Value("${services.crop}") String cropUrl){
  this.repo=repo;this.kafka=kafka;this.http=RestClient.builder().baseUrl(cropUrl).build();
 }
 @PostMapping @ResponseStatus(HttpStatus.CREATED)
 public MarketOrder create(@RequestHeader("X-User-Id") Long consumerId,
                           @RequestHeader("X-User-Role") String role,
                           @Valid @RequestBody OrderRequest req){
  if(!"CONSUMER".equals(role))throw new ResponseStatusException(HttpStatus.FORBIDDEN);
  CropDetails crop;
  try{crop=http.get().uri("/crops/{id}",req.cropId()).retrieve().body(CropDetails.class);}
  catch(RestClientResponseException ex){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Crop unavailable");}
  catch(Exception ex){throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"Crop service unreachable");}
  if(crop==null||crop.quantityKg()==null||crop.pricePerKg()==null||
     crop.quantityKg().compareTo(req.quantityKg())<0)
    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Insufficient crop quantity");
  var order=new MarketOrder();order.consumerId=consumerId;order.cropId=req.cropId();
  order.quantityKg=req.quantityKg();
  order.totalPrice=crop.pricePerKg().multiply(req.quantityKg()).setScale(2,RoundingMode.HALF_UP);
  order.status="CREATED";order=repo.save(order);
  kafka.send("order-events",order.id.toString(),"ORDER_CREATED:"+order.id+":consumer="+consumerId+":total="+order.totalPrice);
  return order;
 }
 @GetMapping("/mine") public List<MarketOrder> mine(@RequestHeader("X-User-Id") Long id){
   return repo.findByConsumerId(id);
 }
}