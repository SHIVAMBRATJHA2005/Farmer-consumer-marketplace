package com.farmermarket.crop;
import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.util.List;
@Entity @Table(name="crops")
class Crop {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 public Long farmerId;
 @Column(nullable=false) public String name;
 @Column(nullable=false,precision=12,scale=2) public BigDecimal quantityKg;
 @Column(nullable=false,precision=12,scale=2) public BigDecimal pricePerKg;
}
interface CropRepository extends JpaRepository<Crop,Long>{}
record CropInput(@NotBlank String name,@NotNull @DecimalMin("0.01") BigDecimal quantityKg,
                 @NotNull @DecimalMin("0.01") BigDecimal pricePerKg){}
@RestController @RequestMapping("/crops")
public class CropController {
 private final CropRepository repo;
 public CropController(CropRepository repo){this.repo=repo;}
 @GetMapping public List<Crop> all(){return repo.findAll();}
 @GetMapping("/{id}") public Crop one(@PathVariable Long id){
  return repo.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Crop not found"));
 }
 @PostMapping @ResponseStatus(HttpStatus.CREATED)
 public Crop add(@RequestHeader("X-User-Id") Long farmerId,@RequestHeader("X-User-Role") String role,
                 @Valid @RequestBody CropInput input){
  if(!"FARMER".equals(role))throw new ResponseStatusException(HttpStatus.FORBIDDEN);
  var c=new Crop();c.farmerId=farmerId;c.name=input.name();
  c.quantityKg=input.quantityKg();c.pricePerKg=input.pricePerKg();
  return repo.save(c);
 }
}