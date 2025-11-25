import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Scanner;

public class ClientTcp {

    private static final int BUFFER_SIZE = 4096;
    private static final String DOWNLOADS_DIR = "downloads";
    private static Socket clientSocket;
    private static PrintWriter writer;
    private static InputStream inputStream;

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        System.out.println("Digite o serverIp");
        String serverIp = scanner.nextLine();
        System.out.println("Digite a porta do server");
        int serverPort = scanner.nextInt();
        scanner.nextLine();
        try{
            clientSocket = new Socket(serverIp, serverPort);
            writer = new PrintWriter(clientSocket.getOutputStream(),true);
            inputStream = clientSocket.getInputStream();

            System.out.println("Conexão estabelecida com " + serverIp + ":" + serverPort);
        
            Thread listenerThread = new Thread(ClientTcp::startServerListener);
            listenerThread.setDaemon(true);
            listenerThread.start();

            startCommandLoop();

        }catch(IOException e){
            System.err.println("Erro de conexão: " + e.getMessage());
        }finally {
            closeConnection();
        }

        
}

        private static void startCommandLoop() {
        try (Scanner scanner = new Scanner(System.in)) {
            while (true) {
                System.out.print("\nComando (SAIR|ARQUIVO nome.ext|CHAT mensagem) > ");
                String commandLine = scanner.nextLine().trim();

                if (commandLine.isEmpty()) continue;

                String[] parts = commandLine.split(" ", 2);
                String command = parts[0].toUpperCase();

                if (command.equals("SAIR")) {
                    writer.println("SAIR");
                    System.out.println("Enviando 'SAIR'. Encerrando...");
                    break;
                } else if (command.equals("ARQUIVO") && parts.length == 2) {
                    writer.println("ARQUIVO|" + parts[1].trim());
                } else if (command.equals("CHAT") && parts.length == 2) {
                    writer.println("CHAT|" + parts[1].trim());
                } else {
                    System.out.println("Comando inválido. Use: SAIR, ARQUIVO <nome>, ou CHAT <mensagem>.");
                }
            }
        }
    }
    private static void startServerListener() {
        
        try (BufferedReader serverReader = new BufferedReader(new InputStreamReader(inputStream))) {
            String serverMessage;
            while ((serverMessage = serverReader.readLine()) != null) {
                
                String[] parts = serverMessage.split("\\|", 4);
                String command = parts[0];

                if (command.equals("TRANSFER_INICIO") && parts.length == 4) {
                    
                    handleFileTransfer(parts[1], parts[2], parts[3]); 
                    
                } else if (command.equals("STATUS")) {
                    String statusType = parts[1];
                    String message = parts.length > 2 ? parts[2] : "";
                    if (statusType.equals("ERRO")) {
                        System.out.println("\n[ERRO do Servidor]: " + message);
                    } else {
                        System.out.println("\n[STATUS do Servidor]: " + statusType + " " + message);
                    }
                    
                } else if (command.equals("CHAT") && parts.length >= 3) {
                    String sender = parts[1];
                    String message = parts[2];
                    System.out.println("\n[CHAT de " + sender + "]: " + message);
                    
                } else {
                    System.out.println("\n[AVISO]: Mensagem desconhecida: " + serverMessage);
                }
            }
            System.out.println("\n[INFO]: Servidor desconectou.");

        } catch (IOException e) {
            System.err.println("Listener encerrado: " + e.getMessage());
        } finally {
            closeConnection();
        }
    }
    private static void handleFileTransfer(String filename, String sizeStr, String expectedHash) {
        try {
            long fileSize = Long.parseLong(sizeStr);
            File downloadDir = new File(DOWNLOADS_DIR);
            downloadDir.mkdirs();
            File file = new File(downloadDir, filename);

            System.out.println("\n--- RECEBENDO ARQUIVO: " + filename + " ---");
            System.out.println("Tamanho esperado: " + fileSize + " bytes");
            System.out.println("Hash SHA-256 esperado: " + expectedHash);
            
            long bytesReceived = 0;
            byte[] buffer = new byte[BUFFER_SIZE];
            
            
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            try (FileOutputStream fos = new FileOutputStream(file)) {
                
                while (bytesReceived < fileSize) {
                    long remaining = fileSize - bytesReceived;
                    
                    int bytesToRead = (int) Math.min(BUFFER_SIZE, remaining); 
                    
                    
                    int bytesRead = inputStream.read(buffer, 0, bytesToRead); 

                    if (bytesRead == -1) {
                        throw new IOException("Conexão fechada pelo servidor antes da conclusão.");
                    }

                    
                    fos.write(buffer, 0, bytesRead);
                    digest.update(buffer, 0, bytesRead);
                    bytesReceived += bytesRead;
                    
                    
                    System.out.printf("\rRecebido: %d/%d bytes (%.2f%%)", bytesReceived, fileSize, (double)bytesReceived * 100 / fileSize);
                }
            }

            System.out.println("\nTransferência concluída com sucesso.");

            
            String actualHash = bytesToHex(digest.digest());
            
            if (actualHash.equals(expectedHash)) {
                System.out.println("INTEGRIDADE: OK! O Hash recebido (" + actualHash.substring(0, 8) + "...) corresponde ao esperado.");
            } else {
                System.out.println("INTEGRIDADE: ERRO! Hash calculado (" + actualHash.substring(0, 8) + "...) NÃO corresponde ao Hash esperado.");
            }


        } catch (IOException | NoSuchAlgorithmException | NumberFormatException e) {
            System.err.println("\nErro durante o recebimento do arquivo: " + e.getMessage());
        }
    }

    private static void closeConnection() {
        try {
            if (clientSocket != null) {
                clientSocket.close();
            }
        } catch (IOException e) {
            System.err.println("Erro ao fechar o socket: " + e.getMessage());
        } finally {
            
            System.exit(0); 
        }
    }

        private static String bytesToHex(byte[] hash) {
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

}