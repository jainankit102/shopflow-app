package helper;

import org.springframework.stereotype.Component;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Component
public class JsonCodec {

    private final JsonMapper mapper;

    public JsonCodec(JsonMapper mapper) {
        this.mapper = mapper;
    }

    public String toJson(Object obj) {
        return mapper.writeValueAsString(obj);
    }

    public <T> T fromJson(String json, Class<T> type){
        try{
            return mapper.readValue(json, type);
        }catch(JacksonException e){
            // throw new PoisonMessageException("Cannot parse " + type.getSimpleName() + ": " + e.getOriginalMessage(), e )
            throw new RuntimeException("Cannot parse string to objct")
        }
    }
}
