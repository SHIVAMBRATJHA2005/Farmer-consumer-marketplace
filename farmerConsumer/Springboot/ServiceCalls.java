@Service
public class PricePredictionService {

    public String predictPrice(){

        RestTemplate rest = new RestTemplate();

        return rest.getForObject(
                "http://localhost:8000/predict?month=5&rainfall=200&demand=50",
                String.class);
    }
}