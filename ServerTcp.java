import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ServerTcp {
    private static final int PORT = 12345;
    private static final int THREAD_POOL_SIZE = 10;
    public static final Set<ClientHandler> activeClients = Collections.synchronizedSet(new HashSet<>());
    public static void main(String[] args) {
        int SIZE = 10;
        ExecutorService pool = Executors.newFixedThreadPool(THREAD_POOL_SIZE);
        new Thread(ServerTcp::startConsoleListener).start();
        try(ServerSocket serverSocket = new ServerSocket(PORT)){
            System.out.println("Servidor iniciado na porta " + PORT + ". Aguardando conexões...");
            while (true) {
                Socket clientSocket = serverSocket.accept();
                System.out.println("Nova conexão aceita de: " + clientSocket.getInetAddress().getHostAddress() + ":" + clientSocket.getPort());
                ClientHandler handler = new ClientHandler(clientSocket);
                activeClients.add(handler);
                pool.execute(handler);
            }
       
        }catch(IOException e){
            System.err.println("Erro ao iniciar ou aceitar conexão: " + e.getMessage());
        }finally{
            pool.shutdown();
        }
    }

    private static void startConsoleListener(){
        try(BufferedReader consoleReader = new BufferedReader(new InputStreamReader(System.in))){
            System.out.println("Digite 'quit' para sair ou uma mensagem para Chat Broadcast.");
            String message;
            while(true){
                System.out.println("Servidor CHAT > ");
                message = consoleReader.readLine();
                if(message==null || message.trim().equalsIgnoreCase("quit") ){
                    System.out.println("Encerrando o servidor...");
                    System.exit(0);
                }else if(!message.trim().isEmpty()){
                    broadcastMessage(message.trim());
                }

            }
        }catch( IOException e){
            System.err.println("Erro na leitura do console: " + e.getMessage());
        }
    }

    private static void broadcastMessage(String message){
        String fullMessage = "CHAT|Servidor|"+ message;
        Set<ClientHandler> handlersToRemove = new HashSet<>();
        for(ClientHandler handler : activeClients){
            try {
                handler.sendMessage(fullMessage);
            } catch (Exception e) {
                handlersToRemove.add(handler);
                handler.closeConnection();
            }
        }
        activeClients.removeAll(handlersToRemove);
        System.out.println("Broadcast enviado. Clientes ativos restantes: " + activeClients.size());
    }
}
