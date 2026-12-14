package attack;

import java.util.List;
import model.AttackResult;

public interface Attack {
    String name();
    List<AttackResult> run(String ciphertext);   // best candidate first
}