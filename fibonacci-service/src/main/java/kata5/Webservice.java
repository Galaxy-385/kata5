package kata5;

public class Webservice {

    private final String id;
    private final String host;
    private final int port;
    private final String consulUrl;

    public Webservice(String id, String host, int port, String consulUrl) {
        this.id = id;
        this.host = host;
        this.port = port;
        this.consulUrl = consulUrl;
    }
}