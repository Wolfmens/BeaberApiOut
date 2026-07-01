package model.request;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import org.apache.commons.lang3.tuple.Pair;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
public class RequestUpdateUserBenzaModel {

    private List<Pair<Boolean, RequestUserCreate>> items;

}
