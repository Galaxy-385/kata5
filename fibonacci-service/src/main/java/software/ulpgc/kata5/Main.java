package software.ulpgc.kata5;

public class Main {

    public static void main(String[] args) throws Exception {
        if (args.length != 5) {
            throw new IllegalArgumentException(
                    "Expected: id host port consulUrl serviceName"
            );
        }

        Webservice webservice = new Webservice(
                args[0],
                args[1],
                Integer.parseInt(args[2]),
                args[3],
                args[4]
        );

        webservice.start();
    }
}
