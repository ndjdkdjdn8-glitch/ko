import com.zombieevolution.ComboLogic;

/** javac -d out src/main/java/com/zombieevolution/ComboLogic.java tools/ComboLogicTest.java; java -cp out ComboLogicTest */
public class ComboLogicTest {
    public static void main(String[] args) {
        for (int i = 0; i < ComboLogic.COMBOS.length; i++) {
            String combo = ComboLogic.COMBOS[i], keys = "";
            for (int k = 0; k < combo.length(); k++) {
                keys = ComboLogic.push(keys, combo.charAt(k));
                int found = ComboLogic.match(keys), wanted = k == combo.length() - 1 ? i : -1;
                if (found != wanted) throw new AssertionError(combo + " step " + k + " gave " + found);
            }
        }
        System.out.println(ComboLogic.COMBOS.length + " combos OK");
    }
}
