package kata5;

public class Main {

    public static void main(String[] args) {
        if (args.length != 4) {
            throw new IllegalArgumentException(
                    "Expected: id host port consulUrl"
            );
        }

        Webservice webservice = new Webservice(
                args[0],
                args[1],
                Integer.parseInt(args[2]),
                args[3]
        );
    }
}
