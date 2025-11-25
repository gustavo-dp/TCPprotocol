import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.net.Socket;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public class ClientHandler implements Runnable{
    private final Socket clientSocket;
    private PrintWriter writer;
    private BufferedReader reader;
    private final String clientInfo;
    private static final String FILES_DIR = "server_files";
    private static final int BUFFER_SIZE = 4096;

    public ClientHandler(Socket socket){
        this.clientSocket = socket;
        this.clientInfo = socket.getInetAddress().getHostAddress() + ":" + socket.getPort();
        new File(FILES_DIR).mkdirs();
    }

    public void sendMessage(String message) throws IOException{
        if(writer !=null){
            writer.println(message);
        }
    }

    @Override
    public void run(){
        try{
            writer = new PrintWriter(clientSocket.getOutputStream(), true);
            reader = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
            
            String request;

            while ((request = reader.readLine())!=null) {
                System.out.println("Recebido de " + clientInfo + ": " + request);

                String[] parts = request.split("\\|", 2);
                String command = parts[0];

                switch(command){
                    case "SAIR":
                        System.out.println("Cliente " + clientInfo + " solicitou 'SAIR'.");
                        return;
                    
                    case "ARQUIVO":
                        if(parts.length>1){
                            handleFileRequest(parts[1]);
                        }else{
                            sendMessage("STATUS|ERRO|Formato de ARQUIVO incorreto.");
                        }
                        break;
                    case "CHAT":
                        if(parts.length>1){
                            String message = parts[1];
                            System.out.println("[CHAT de " + clientInfo + "]: " + message);
                        }
                        break;
                    default:
                        sendMessage("STATUS|ERRO|Comando desconhecido: " + command);
                    }
            }


        }catch(IOException e){
            System.err.println("Conexão perdida com " + clientInfo + ": " + e.getMessage());
        }finally {
            closeConnection();
        }
    }
    private void handleFileRequest(String filename) throws IOException{
        File file = new File(FILES_DIR, filename);

        if(!file.exists() || file.isDirectory()){
            sendMessage("STATUS|ERRO|Arquivo '" + filename + "' nao encontrado.");
            return;
        }

        try {
            long fileSize = file.length();
            String fileHash = calculateSha256(file);

            String header = "TRANSFER_INICIO|" + file.getName() + "|" + fileSize + "|" + fileHash;
            sendMessage(header);
            System.out.println("Servidor: Iniciando transferência de " + file.getName() + " para " + clientInfo);
            try
            (FileInputStream fis = new FileInputStream(file);
            OutputStream os = clientSocket.getOutputStream()){
                byte[] buffer = new byte[BUFFER_SIZE];
                int bytesRead;
                while((bytesRead = fis.read(buffer))!=-1){
                    os.write(buffer,0,bytesRead);
                }
                os.flush();
            }
            System.out.println("Servidor: Transferência de " + file.getName() + " concluída.");

        } catch (NoSuchAlgorithmException e) {
            sendMessage("STATUS|ERRO|Erro interno: Hash SHA-256 indisponível.");
            System.err.println("Erro de Hash: " + e.getMessage());
        }catch(IOException e){

            System.err.println("Erro durante a transferência de arquivo para " + clientInfo + ": " + e.getMessage());
            throw e;
        }
    }

    private String calculateSha256(File file) throws IOException, NoSuchAlgorithmException{
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try(FileInputStream fis = new FileInputStream(file)){
            byte[] buffer = new byte[BUFFER_SIZE];
            int bytesRead;
            while((bytesRead = fis.read(buffer))!=-1){
                digest.update(buffer,0, bytesRead);
            }
        }
        byte[] hashBytes = digest.digest();
        return bytesToHex(hashBytes);
    }

    private String bytesToHex(byte[] hash) {
    StringBuilder hexString = new StringBuilder(2 * hash.length);
    for (int i = 0; i < hash.length; i++) {
        String hex = Integer.toHexString(0xff & hash[i]);
        if (hex.length() == 1) {
            hexString.append('0');
        }
        hexString.append(hex);
    }
    return hexString.toString();
    }
    public void closeConnection() {
        try {
            if (clientSocket != null) {
                clientSocket.close();
            }
        } catch (IOException e) {
            System.err.println("Erro ao fechar o socket: " + e.getMessage());
        } finally {
            ServerTcp.activeClients.remove(this); // Remove da lista de ativos
            System.out.println("Conexão com " + clientInfo + " fechada. Ativos: " + ServerTcp.activeClients.size());
        }
    }

    
}
