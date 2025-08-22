package ru.example.fixAttach3;

import org.apache.http.HttpEntity;
import org.apache.http.HttpHost;
import org.apache.http.auth.AuthScope;
import org.apache.http.auth.NTCredentials;
import org.apache.http.auth.UsernamePasswordCredentials;
import org.apache.http.client.CredentialsProvider;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.conn.ssl.SSLConnectionSocketFactory;
import org.apache.http.conn.ssl.TrustAllStrategy;
import org.apache.http.impl.client.BasicCredentialsProvider;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.impl.client.ProxyAuthenticationStrategy;
import org.apache.http.ssl.SSLContexts;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import ru.example.fixAttach3.models.*;
import ru.example.fixAttach3.repo.IAttachmentFromEisRepo;
import ru.example.fixAttach3.repo.IDocumentsAttachmentRepo;
import org.apache.commons.io.FilenameUtils;

import java.io.*;
import java.nio.file.*;
import java.security.KeyManagementException;
import java.security.KeyStoreException;
import java.security.NoSuchAlgorithmException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Scanner;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@SpringBootApplication
public class FixAttach3Application implements CommandLineRunner {

    private final IAttachmentFromEisRepo attachmentFromEisRepo;

    private final IDocumentsAttachmentRepo documentsAttachmentRepo;

    //CompletableFuture для операции loadAttachments
    private CompletableFuture<Integer> loadAttachmentsFuture;

    //ExecutorService для загрузки вложений из ЕИС
    private ExecutorService executorServiceAttachmentsFuture;

    //CompletableFuture для операции extract
    private CompletableFuture<Void> extractFuture;

    //ExecutorService для загрузки вложений из ЕИС
    private ExecutorService executorServiceExtract;

    //CompletableFuture для операции extract
    private CompletableFuture<Void> scanDirFuture;

    //scanDirServiceExtract для загрузки вложений из ЕИС
    private ExecutorService scanDirServiceExtract;

    //ExecutorService для загрузки вложений из ЕИС
    private ExecutorService findAttachmentExtract;

    //CompletableFuture для операции extract
    private CompletableFuture<Void> findAttachmentFuture;

    private CloseableHttpClient httpClient;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public FixAttach3Application(IAttachmentFromEisRepo attachmentFromEisRepo, IDocumentsAttachmentRepo documentsAttachmentRepo) {
        this.attachmentFromEisRepo = attachmentFromEisRepo;
        this.documentsAttachmentRepo = documentsAttachmentRepo;
    }

    public static void main(String[] args) {
        SpringApplication.run(FixAttach3Application.class, args);
    }

    @Override
    public void run(String... args) throws IOException {
        Scanner scanner = new Scanner(System.in);
        String command;
        System.out.println("Приложение запущено. Введите команду:");

        while (true) {
            System.out.print("> ");
            command = scanner.nextLine().trim();

            if ("exit".equalsIgnoreCase(command)) {
                System.out.println("Завершение работы приложения.");
                break;
            }
            // Обработка введенной команды
            handleCommand(command);
        }

        scanner.close();
    }

    private void handleCommand(String command) throws IOException {
        String[] splitCommand = command.toLowerCase().split(" ");
        if (splitCommand.length <= 0) {
            System.out.println("Нет команды для выполнения.");
        }
        String startCommand = splitCommand[0];

        switch (startCommand) {
            case "help":
                System.out.println("Доступные команды: help, status, exit, extract <source destination>, stopextract, " +
                        "scanDir <pathToDir>, stopscandir, findAttachment, stopfindattachment, loadAttachments <needProxy ,baseDir, threadsCount, speedLimit>," +
                        " stopLoadAttachments ...");
                break;
            case "status":
                if (extractFuture != null && !extractFuture.isDone()) {
                    System.out.println("Операция extract выполняется.");
                } else {
                    System.out.println("Операция extract НЕ выполняется.");
                }
                if (loadAttachmentsFuture != null && !loadAttachmentsFuture.isDone()) {
                    System.out.println("Операция loadAttachments выполняется.");
                } else {
                    System.out.println("Операция loadAttachments НЕ выполняется.");
                }
                if (scanDirFuture != null && !scanDirFuture.isDone()) {
                    System.out.println("Операция scanDir выполняется.");
                } else {
                    System.out.println("Операция scanDir НЕ выполняется.");
                }
                if (findAttachmentFuture != null && !findAttachmentFuture.isDone()) {
                    System.out.println("Операция findAttachment выполняется.");
                } else {
                    System.out.println("Операция findAttachment НЕ выполняется.");
                }
                break;
            //Команда для распаковки файлов
            case "extract":
                if (splitCommand.length < 3) {
                    System.out.println("Недостаточно параметров. Формат команды extract: extract <source> <destination>.");
                    break;
                } else {
                    if (executorServiceExtract != null) {
                        executorServiceExtract.shutdownNow();
                    }
                    System.out.println("Создаем executorServiceExtract.");
                    executorServiceExtract = Executors.newSingleThreadExecutor();
                    extractFuture = CompletableFuture.runAsync(() -> unzipArchives(Paths.get(command.toLowerCase().split(" ")[1]), Paths.get(command.toLowerCase().split(" ")[2])), executorServiceExtract);
                    extractFuture.thenAccept(result -> System.out.println("Распаковка завершена."));
                    break;
                }
                //Команда остановки для распаковки файлов
            case "stopextract":
                if (extractFuture != null && !extractFuture.isDone()) {
                    System.out.println("Операция по распаковке сейчас активна, завершаем её.");
                    try {
                        extractFuture.cancel(Boolean.TRUE);
                        extractFuture.completeExceptionally(new RuntimeException("Отмена операции"));
                        executorServiceExtract.shutdownNow();
                    } catch (Exception e) {
                        System.out.println("Ошибка: " + e.getMessage());
                    }
                } else {
                    System.out.println("Операция по распаковке не выполняется.");
                }
                break;
            //Команда для сбора документов из папки в таблицу AttachmentFromEis
            case "scandir":
                if (splitCommand.length < 2) {
                    System.out.println("Недостаточно параметров. Формат команды scanDir: extract <source> <destination>.");
                    break;
                } else {
                    if (scanDirServiceExtract != null) {
                        scanDirServiceExtract.shutdownNow();
                    }
                    scanDirServiceExtract = Executors.newSingleThreadExecutor();
                    scanDirFuture = CompletableFuture.runAsync(() -> scanDir(Paths.get(command.toLowerCase().split(" ")[1])), scanDirServiceExtract);
                    scanDirFuture.thenAccept(result -> System.out.println("Добавление файлов в базу завершено."));
                    break;
                }
                //Бежим по всем необработанным файлам из attachment_from_eis, ищем в них вложения и сопоставляем их с
                //вложениями из document_attachment. Если они найдены, то заполняем поле fileEisPath в document_attachment
            case "stopscandir":
                if (scanDirFuture != null && !scanDirFuture.isDone()) {
                    System.out.println("Операция по сканированию директории активна, завершаем её.");
                    try {
                        scanDirFuture.cancel(Boolean.TRUE);
                        scanDirFuture.completeExceptionally(new RuntimeException("Отмена операции"));
                        scanDirServiceExtract.shutdownNow();
                    } catch (Exception e) {
                        System.out.println("Ошибка: " + e.getMessage());
                    }
                } else {
                    System.out.println("Операция по сканированию директории не выполняется.");
                }
                break;
            case "findattachment":
                if (findAttachmentExtract != null) {
                    findAttachmentExtract.shutdownNow();
                }
                findAttachmentExtract = Executors.newSingleThreadExecutor();
                findAttachmentFuture = CompletableFuture.runAsync(() -> findattachment(), findAttachmentExtract);
                findAttachmentFuture.thenAccept(result -> System.out.println("Сопоставление файлов завершено."));
                break;
            case "stopfindattachment":
                if (findAttachmentFuture != null && !findAttachmentFuture.isDone()) {
                    System.out.println("Операция по сканированию директории активна, завершаем её.");
                    try {
                        findAttachmentFuture.cancel(Boolean.TRUE);
                        findAttachmentFuture.completeExceptionally(new RuntimeException("Отмена операции"));
                        findAttachmentExtract.shutdownNow();
                    } catch (Exception e) {
                        System.out.println("Ошибка: " + e.getMessage());
                    }
                } else {
                    System.out.println("Операция по  не выполняется.");
                }
                break;
            //Загружаем вложения для Краснодара. Пробегаем по всем записям таблицы  document_attachment где не пустое поле
            //file_eis_path и в поле attachment_execute_state null или SET_ATTACHMENT_URL
            case "loadattachments":
                if (splitCommand.length < 5) {
                    System.out.println("Недостаточно параметров. Формат команды loadAttachments: loadAttachments <needProxy ,baseDir, threadsCount, speedLimit>.");
                    break;
                } else {
                    System.out.println("Началась загрузка вложений.");
                    //Инициация клиента для скачивания вложений
                    initHttpClient(command.toLowerCase().split(" ")[1]);
                    // Создаем запрос
                    Integer threadsCountInt = Integer.valueOf(command.toLowerCase().split(" ")[3]);
                    if (executorServiceAttachmentsFuture != null) {
                        executorServiceAttachmentsFuture.shutdownNow();
                    }
                    executorServiceAttachmentsFuture = Executors.newFixedThreadPool(threadsCountInt);
                    loadAttachmentsFuture = CompletableFuture.supplyAsync(() -> loadAttachments(command.toLowerCase().split(" ")[2], threadsCountInt, command.toLowerCase().split(" ")[4], executorServiceAttachmentsFuture));
                    loadAttachmentsFuture.thenAccept(result -> {
                        System.out.println("Загрузка вложений завершена. Загружено " + result + " файлов.");
                    });
                }
                break;
            case "stoploadattachments":
                stopLoadAttachments();
                break;
            default:
                System.out.println("Неизвестная команда. Введите 'help' для списка доступных команд.");
                break;
        }
    }

    private void stopLoadAttachments() {
        if (loadAttachmentsFuture != null && !loadAttachmentsFuture.isDone()) {
            System.out.println("Операция по загрузке файлов сейчас активна, завершаем её.");
            try {
                if (executorServiceAttachmentsFuture != null) {
                    executorServiceAttachmentsFuture.shutdownNow();
                }
                loadAttachmentsFuture.cancel(Boolean.TRUE);
            } catch (Exception e) {
                System.out.println("Ошибка: " + e.getMessage());
            }
        } else {
            System.out.println("Операция по загрузке файлов не выполняется.");
        }
    }

    private void testDownLoad() {

        String uri = "https://zakupki.gov.ru/44fz/filestore/public/1.0/download/rgk2/file.html?uid=B6A878F30BA9774AE05324548D0AE580";
        //uri = "https://encrypted-tbn1.gstatic.com/faviconV2?url=https://www.flaticon.com&client=IMAGE_SEARCH&size=24&type=FAVICON&fallback_opts=TYPE,SIZE,URL";
        String first = "D:\\NTPSource\\fixAttach3\\BinaryData\\test.txt";

//        Path target = Paths.get("D:\\NTPSource\\fixAttach3\\BinaryData\\test.txt");
//        URL website = null;
//        try {
//            website = new URL(uri);
//        } catch (MalformedURLException e) {
//            throw new RuntimeException(e);
//        }
//        try (InputStream in = website.openStream()) {
//            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
//        } catch (IOException e) {
//            throw new RuntimeException(e);
//        }

        NTCredentials ntCreds = new NTCredentials("gz-proxy", "jwfRf0d86", null, null);
        CredentialsProvider credsProvider = new BasicCredentialsProvider();

        credsProvider.setCredentials(
                new AuthScope("proxy.krista.ru", 8080),
                new UsernamePasswordCredentials("gz-proxy", "jwfRf0d86"));

        try {
            httpClient = HttpClients.custom()
                    .setProxy(new HttpHost("proxy.krista.ru", 8080))
                    .setDefaultCredentialsProvider(credsProvider)
                    .setUserAgent("Mozilla/5.0 (compatible; AcmeInc/1.0)")
                    .setProxyAuthenticationStrategy(new ProxyAuthenticationStrategy())
                    .setSSLSocketFactory(new SSLConnectionSocketFactory(SSLContexts.custom()
                            .loadTrustMaterial(null, new TrustAllStrategy())
                            .build()))
                    .build();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        } catch (KeyManagementException e) {
            throw new RuntimeException(e);
        } catch (KeyStoreException e) {
            throw new RuntimeException(e);
        }

        HttpGet request = new HttpGet(uri);

        try (CloseableHttpResponse response = httpClient.execute(request)) {
            HttpEntity entity = response.getEntity();
            int statusCode = response.getStatusLine().getStatusCode();
            if (statusCode != 200) {
                throw new IOException("Ошибка при скачивании файла, код ответа: " + statusCode);
            }
            // Получаем путь к файлу
            Path path = Paths.get(first);
            // Проверяем, существует ли директория
            Path directory = path.getParent();
            if (directory != null && !Files.exists(directory)) {
                // Если директория не существует, создаем её
                Files.createDirectories(directory);
            }

            byte[] buffer = new byte[8192]; // 8 KB
            // Скачивание и сохранение файла с использованием буферов
            try (InputStream inputStream = entity.getContent();
                 BufferedInputStream bis = new BufferedInputStream(inputStream);
                 OutputStream outputStream = new FileOutputStream(first);
                 BufferedOutputStream bos = new BufferedOutputStream(outputStream)) {

                int bytesRead;
                while ((bytesRead = bis.read(buffer)) != -1) {
                    bos.write(buffer, 0, bytesRead);
                }

                System.out.println("Файл успешно скачан и сохранен в " + first);
            }


        } catch (IOException e) {
            System.out.println("Ошибка при скачивании файла: " + e.getMessage());
        }
    }

    private void initHttpClient(String needProxy) {
        if ("1".equals(needProxy)) {
            initHttpClientWithProxy();
        } else {
            initHttpClientNoProxy();
        }
    }

    private void initHttpClientWithProxy() {
        if (httpClient == null) {
            NTCredentials ntCreds = new NTCredentials("gz-proxy", "jwfRf0d86", null, null);
            CredentialsProvider credsProvider = new BasicCredentialsProvider();

            credsProvider.setCredentials(
                    new AuthScope("proxy.krista.ru", 8080),
                    new UsernamePasswordCredentials("gz-proxy", "jwfRf0d86"));

            try {
                httpClient = HttpClients.custom()
                        .setProxy(new HttpHost("proxy.krista.ru", 8080))
                        .setDefaultCredentialsProvider(credsProvider)
                        .setUserAgent("Mozilla/5.0 (compatible; AcmeInc/1.0)")
                        .setProxyAuthenticationStrategy(new ProxyAuthenticationStrategy())
                        .setSSLSocketFactory(new SSLConnectionSocketFactory(SSLContexts.custom()
                                .loadTrustMaterial(null, new TrustAllStrategy())
                                .build()))
                        .build();
            } catch (NoSuchAlgorithmException e) {
                throw new RuntimeException(e);
            } catch (KeyManagementException e) {
                throw new RuntimeException(e);
            } catch (KeyStoreException e) {
                throw new RuntimeException(e);
            }
        }
    }

    private void initHttpClientNoProxy() {
        if (httpClient == null) {
            CredentialsProvider credsProvider = new BasicCredentialsProvider();
            httpClient = HttpClients.custom()
                    .setDefaultCredentialsProvider(credsProvider)
                    .setUserAgent("Mozilla/5.0 (compatible; AcmeInc/1.0)")
                    .build();
        }
    }

    @Transactional
    public Integer loadAttachments(String baseDir, Integer threadsCountInt, String speedLimit, ExecutorService executorService) {
        Integer downLoadedFilesCount = 0;
        Integer speedLimitInt = Integer.parseInt(speedLimit);
        //Получаем данные для загрузки
        Integer packetSize = 20;
        Pageable pageSize = PageRequest.of(0, packetSize);
        System.out.println("Начинаем загрузку вложений. Размер пакета - " + packetSize + "; Количество потоков - " + threadsCountInt + "; Ограничение скорости - " + speedLimitInt);
        Page<DocumentAttachment> documentAttachmentPage = documentsAttachmentRepo.findDocumentAttachmentByFileEisPathIsNotNullAndAttachmentExecuteStateIsNullOrAttachmentExecuteStateEquals(DocumentAttachmentStatus.SET_ATTACHMENT_URL, pageSize);
        while (!documentAttachmentPage.isEmpty()) {
            pageSize = pageSize.next();
            List<DocumentAttachment> documentAttachmentList = documentAttachmentPage.getContent();
            //
            // Разбиваем порцию данных на более мелкие части, количество частей зависит от количества потоков
            int chunkSize = (int) Math.ceil((double) packetSize / threadsCountInt);
            List<List<DocumentAttachment>> chunks = splitDataBatch(documentAttachmentList, chunkSize);
            // Отправляем обработку каждой части в отдельный поток
            System.out.println("chunks - " + chunks.size());
            List<CompletableFuture<Integer>> futures = new ArrayList<>();
            for (List<DocumentAttachment> chunk : chunks) {
                Long time = System.currentTimeMillis();
                CompletableFuture<Integer> future = CompletableFuture.supplyAsync(() -> downloadFiles(chunk, speedLimitInt, baseDir), executorService);
                futures.add(future);
            }
            // Ждем завершения всех задач
            downLoadedFilesCount = downLoadedFilesCount + getAllResults(futures);
            System.out.println("Скачано файлов: " + downLoadedFilesCount);
            //
            documentAttachmentPage = documentsAttachmentRepo.findDocumentAttachmentByFileEisPathIsNotNullAndAttachmentExecuteStateIsNullOrAttachmentExecuteStateEquals(DocumentAttachmentStatus.SET_ATTACHMENT_URL, pageSize);
        }
        return downLoadedFilesCount;
    }

    private Integer getAllResults(List<CompletableFuture<Integer>> futures) {
        // Ожидаем завершение всех CompletableFuture
        CompletableFuture<Void> allOf = CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));

        // Блокируем основной поток до завершения всех futures
        allOf.join();

        // Собираем результаты из каждого CompletableFuture
        return futures.stream()
                .mapToInt(CompletableFuture::join) // Используем join для получения результатов
                .sum();
    }

    @Transactional
    public Integer downloadFiles(List<DocumentAttachment> part, Integer speedLimintInt, String baseDir) {
        try {
            Integer downLoadedFiles = 0;
            Integer delayCount = 1;
            // Логика обработки каждого элемента
            for (DocumentAttachment documentAttachment : part) {
                if (documentAttachment.getFilePath() == null
                        || documentAttachment.getFilePath().isEmpty()
                        || documentAttachment.getFileEisPath() == null
                        || documentAttachment.getFileEisPath().isEmpty()) {
                    continue;
                }
                String filePath = baseDir + documentAttachment.getFilePath();
                if (Files.exists(Paths.get(filePath))) {
                    System.out.println(String.format("Файл %s уже был загружен ранее", filePath));
                    documentAttachment.setAttachmentExecuteState(DocumentAttachmentStatus.ATTACHMENT_DOWNLOADED);
                    documentsAttachmentRepo.save(documentAttachment);
                    continue;
                }
                System.out.println("Начинаем загрузку файла " + Paths.get(filePath).getFileName());
                // Создаем запрос
                HttpGet request = new HttpGet(documentAttachment.getFileEisPath());
                //System.out.println("Создали запрос");
                try (CloseableHttpResponse response = httpClient.execute(request)) {
                    //System.out.println("Статус запроса:"+response.getStatusLine().getStatusCode());
                    HttpEntity entity = response.getEntity();
                    int statusCode = response.getStatusLine().getStatusCode();
                    if (statusCode != 200) {
                        if (statusCode == 429) {
                            try {
                                System.out.println("Ответ от сервера 429, спим секунду.");
                                Thread.sleep(1000 * delayCount);
                                delayCount++;
                            } catch (InterruptedException e) {
                                throw new RuntimeException(e);
                            }
                        }
                        throw new IOException("Ошибка при скачивании файла, код ответа: " + statusCode);
                    }
                    // Получаем путь к файлу
                    Path path = Paths.get(filePath);
                    // Проверяем, существует ли директория
                    Path directory = path.getParent();
                    if (directory != null && !Files.exists(directory)) {
                        // Если директория не существует, создаем её
                        Files.createDirectories(directory);
                        System.out.println("Создали папку " + directory);
                    }

                    Long time = System.currentTimeMillis();
                    long fileSize = 1;
                    byte[] buffer = new byte[8192]; // 8 KB
                    // Скачивание и сохранение файла с использованием буферов
                    //System.out.println("Скачивание файла из ответа");
                    try (InputStream inputStream = entity.getContent();
                         BufferedInputStream bis = new BufferedInputStream(inputStream);
                         OutputStream outputStream = new FileOutputStream(filePath);
                         BufferedOutputStream bos = new BufferedOutputStream(outputStream)) {
                        //System.out.println("Создали потоки для скачивания");
                        int bytesRead;
                        while ((bytesRead = bis.read(buffer)) != -1) {
                            //System.out.print("Скачали порцию данных;");
                            bos.write(buffer, 0, bytesRead);
                            fileSize = fileSize + bytesRead;
                        }
                        //System.out.println("Закончили скачивание");
                        //System.out.println("Файл успешно скачан и сохранен в " + filePath);
                    }
                    //System.out.println("Закрыли потоки.");
                    downLoadedFiles++;
                    documentAttachment.setAttachmentExecuteState(DocumentAttachmentStatus.ATTACHMENT_DOWNLOADED);
                    //System.out.println("Обновили состояние записи в бд");
                    documentsAttachmentRepo.save(documentAttachment);
                    //System.out.println("Сохранили состояние в системе");
                    try {
                        Long endTime = System.currentTimeMillis();
                        System.out.println("Скачался файл размером " + fileSize / 1048576 + " мб; время скачивания " + ((endTime - time + 1)) / 1000 + "сек ;скорость скачивания - " + Double.valueOf((Double.valueOf(fileSize)/1024)) / Double.valueOf((double) (endTime - time + 1) / 1000) + " кб/сек");
                    } catch (Exception e) {
                        System.out.println(e.getMessage());
                    }
                } catch (IOException e) {
                    System.out.println("Ошибка при скачивании файла: " + e.getMessage());
                }
                if (Thread.currentThread().isInterrupted()) {
                    System.out.println("Выполнение потока было прервано.");
                    return downLoadedFiles;
                }
            }
            return downLoadedFiles;
        } catch (Exception e) {
            System.out.println(e.getMessage());
            return 0;
        }
    }

    private List<List<DocumentAttachment>> splitDataBatch(List<DocumentAttachment> dataBatch, int chunkSize) {
        List<List<DocumentAttachment>> chunks = new ArrayList<>();
        for (int i = 0; i < dataBatch.size(); i += chunkSize) {
            chunks.add(dataBatch.subList(i, Math.min(i + chunkSize, dataBatch.size())));
        }
        return chunks;
    }


    @Transactional
    public void findattachment() {
        AtomicInteger counter = new AtomicInteger();
        counter.set(0);
        Long time = System.currentTimeMillis();
        //Бежим по всем не обработанным файлам
        Integer packetSize = 300;
        //Время обработки всей группы файлов
        Long partTime;
        //Время парсинга файла
        AtomicReference<Long> parseFileTime = new AtomicReference<>();
        //Время поиска файла в таблице documentsAttachment
        AtomicReference<Long> findInDocumentsAttachmentTime = new AtomicReference<>();
        AtomicReference<Integer> countFindInDocumentsAttachmentTime = new AtomicReference<>();
        //Время поиска вложения и обновления таблице documentsAttachment
        AtomicReference<Long> findAttachAndUpdateDocumentsAttachment = new AtomicReference<>();
        AtomicReference<Integer> countFindAttachAndUpdateDocumentsAttachment = new AtomicReference<>();
        //Количество обработанный файлов в пакете
        AtomicReference<Integer> executedFilesCount = new AtomicReference<>();
        Pageable pageSize = PageRequest.of(0, packetSize);
        Page<AttachmentFromEis> allProductsPage = attachmentFromEisRepo.findAttachmentFromEisByDocumentExecuteStatusEquals(AttachmentFileStatus.NOT_PROCESSED, pageSize);
        while (!allProductsPage.isEmpty()) {
            pageSize = pageSize.next();
            List<AttachmentFromEis> attachmentFromEisList = allProductsPage.getContent();
            partTime = System.currentTimeMillis();
            parseFileTime.set(0L);
            findInDocumentsAttachmentTime.set(0L);
            findAttachAndUpdateDocumentsAttachment.set(0L);
            countFindInDocumentsAttachmentTime.set(0);
            countFindAttachAndUpdateDocumentsAttachment.set(0);
            executedFilesCount.set(0);
            attachmentFromEisList.forEach(file -> {
                try {
                    processFile(parseFileTime,
                            findInDocumentsAttachmentTime,
                            countFindInDocumentsAttachmentTime,
                            findAttachAndUpdateDocumentsAttachment,
                            countFindAttachAndUpdateDocumentsAttachment,
                            executedFilesCount,
                            file);
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
                //attachmentFromEisRepo.save(file);
                counter.addAndGet(1);
            });
            if (Thread.currentThread().isInterrupted()) {
                System.out.println("Выполнение потока было прервано.");
                return;
            }
            System.out.println("Обработано " + counter.get());
            try {
                System.out.println("Пакет из " + executedFilesCount.get() + " файлов обработался за - " + (System.currentTimeMillis() - partTime) / 1000 + " сек.");
                System.out.println("Время парсинга всех файлов  " + parseFileTime.get() + " мсек.");
                System.out.println("Среднее время парсинга файла  " + parseFileTime.get() / executedFilesCount.get() + " мсек.");
                if (findInDocumentsAttachmentTime.get() > 0) {
                    System.out.println("Время поиска в таблице documentsAttachment " + findInDocumentsAttachmentTime.get() + " мсек.");
                    System.out.println("Среднее время поиска в таблице documentsAttachment " +
                            findInDocumentsAttachmentTime.get() / countFindInDocumentsAttachmentTime.get() + " мсек.");
                }
                if (countFindAttachAndUpdateDocumentsAttachment.get() > 0) {
                    System.out.println("Время поиска вложений и обновления таблицы  documentsAttachment " +
                            findAttachAndUpdateDocumentsAttachment.get() + " мсек.");
                    System.out.println("Среднее время поиска вложений и обновления таблицы  documentsAttachment " +
                            findAttachAndUpdateDocumentsAttachment.get() / countFindAttachAndUpdateDocumentsAttachment.get() + " мсек.");
                }
            } catch (Exception e) {
                System.out.println("Ошибка при выводе в лог времени: " + e.getMessage());
            }
            Long temp = System.currentTimeMillis();
            allProductsPage = attachmentFromEisRepo.findAttachmentFromEisByDocumentExecuteStatusEquals(AttachmentFileStatus.NOT_PROCESSED, pageSize);
            System.out.println("Время для получения следующей порции данных : " + (System.currentTimeMillis() - temp) / 1000 + " сек.");
            temp = System.currentTimeMillis();
            //attachmentFromEisRepo.saveAllAndFlush(attachmentFromEisList);
            //attachmentFromEisRepo.saveAll(attachmentFromEisList);
            saveAttachmentFromEisList(attachmentFromEisList);
            System.out.println("Время обновления таблицы  attachmentFromEis : " + (System.currentTimeMillis() - temp) / 1000 + " сек.");
        }
        System.out.println("Время выполнения - " + (System.currentTimeMillis() - time) / 1000 + " сек.");
    }

    private void saveAttachmentFromEisList(List<AttachmentFromEis> attachmentFromEisList) {
        String sql = "UPDATE attachment_from_eis SET document_execute_status = ? WHERE id = ?";
        List<Object[]> batchArgs = attachmentFromEisList.stream()
                .map(update -> new Object[]{update.getDocumentExecuteStatus().toString(), update.getId()})
                .collect(Collectors.toList());
        jdbcTemplate.batchUpdate(sql, batchArgs, new int[]{Types.VARCHAR, Types.BIGINT});
        //jdbcTemplate.update(sql, batchArgs);
    }

    @Transactional
    public void processFile(AtomicReference<Long> parseFileTime, AtomicReference<Long> findInDocumentsAttachmentTime, AtomicReference<Integer> countFindInDocumentsAttachmentTime, AtomicReference<Long> findAttachAndUpdateDocumentsAttachment, AtomicReference<Integer> countFindAttachAndUpdateDocumentsAttachment, AtomicReference<Integer> executedFilesCount, AttachmentFromEis file) throws IOException {
        executedFilesCount.updateAndGet(v -> v + 1);
        Long temp = System.currentTimeMillis();
        EisDocumentInfo documentInfo = EisDocumentInfo.parse(Files.newInputStream(Paths.get(file.getFilePath())));
        parseFileTime.set(parseFileTime.get() + (System.currentTimeMillis() - temp));
        if (documentInfo.getXmlAttachmentList() == null || documentInfo.getXmlAttachmentList().isEmpty()) {
            //System.out.println(String.format("Документ %s не содержит вложений.", file.getFilePath()));
            file.setDocumentExecuteStatus(AttachmentFileStatus.WITHOUT_ATTACHMENTS);
        } else //Если получилось распознать файл, то ищем его в нашем хранилище
            if (documentInfo != null && documentInfo.getExternalId() != null) {
                temp = System.currentTimeMillis();
                countFindInDocumentsAttachmentTime.updateAndGet(v -> v + 1);
                //Поиск происходит по 2м полям id (externalId в xml) документа в системе и eisUid (id в xml)
                List<DocumentAttachment> eisDocumentInfos = new ArrayList<>();
                if (documentInfo.getExternalId() != null && !documentInfo.getExternalId().isEmpty() && isNumeric(documentInfo.getExternalId())) {
                    eisDocumentInfos =
                            documentsAttachmentRepo.findDocumentAttachmentByDocumentId(Long.valueOf(documentInfo.getExternalId()));
                }
                //Если по external не нашли, то ищем по eisId
                if (eisDocumentInfos.isEmpty() && documentInfo.getId() != null && !documentInfo.getId().isEmpty()) {
                    eisDocumentInfos = documentsAttachmentRepo.findDocumentAttachmentByEisId(documentInfo.getId());
                }
                findInDocumentsAttachmentTime.set(findInDocumentsAttachmentTime.get() + (System.currentTimeMillis() - temp));
                //Если документ не нашли, то записываем в лог сообщение, ставим метку и идем дальше.
                if (eisDocumentInfos.isEmpty()) {
                    //System.out.println(String.format("Документ %s не найден в нашей системе, он исключен из обработки.", file.getFilePath()));
                    file.setDocumentExecuteStatus(AttachmentFileStatus.NOT_FOUND);
                } else {
                    temp = System.currentTimeMillis();
                    countFindAttachAndUpdateDocumentsAttachment.updateAndGet(v -> v + 1);
                    //Если документ нашли, то ставим метку, что он обрабатывается
                    file.setDocumentExecuteStatus(AttachmentFileStatus.IN_PROCESS);
                    //Получаем список вложений которые могут быть в XML
                    eisDocumentInfos.forEach(documentAttachment -> {
                                //Ищем документ среди вложений xml
                                List<XMLAttachment> xmlAttachmentList = documentInfo.getXmlAttachmentList().stream().filter(f -> f.getFileName() != null &&
                                        f.getFileName().equals(documentAttachment.getFileName())).collect(Collectors.toList());
                                if (xmlAttachmentList.isEmpty()) {
                                    //System.out.println(String.format("Вложение %s не было найдено в xml файле.", documentAttachment.getFileName()));
                                } else {
                                    // Записываем ссылку на файл в ЕИС и проставляем статус записи.
                                    documentAttachment.setFileEisPath(xmlAttachmentList.get(0).getFileUrl());
                                    documentAttachment.setAttachmentExecuteState(DocumentAttachmentStatus.SET_ATTACHMENT_URL);
                                    documentsAttachmentRepo.save(documentAttachment);
                                    //TODO - нужно вынести в отдельный поток
                                    //Скачиваем вложения
                                    //loadEisAttachemnt(documentAttachment.getFileEisPath(), documentAttachment.getFilePath());
                                }
                            }
                    );
                    file.setDocumentExecuteStatus(AttachmentFileStatus.PROCESSED);
                    findAttachAndUpdateDocumentsAttachment.set(findAttachAndUpdateDocumentsAttachment.get() + (System.currentTimeMillis() - temp));
                }
            }
    }

    @Transactional
    public void scanDir(Path path) {
        long startTime = System.currentTimeMillis();
        System.out.println("Начали запись файлов в базу...");
        try (Stream<Path> fileStream = Files.walk(path)) {
            HashSet<String> existingFilePaths = attachmentFromEisRepo.findAllFilePaths();

            List<AttachmentFromEis> newFiles = fileStream
                    .filter(Files::isRegularFile)
                    .filter(fl -> "xml".equals(FilenameUtils.getExtension(fl.toString())))
                    .map(Path::toAbsolutePath)
                    .map(Path::toString)
                    .filter(filePath -> !existingFilePaths.contains(filePath)) // Только новые файлы
                    .map(AttachmentFromEis::new)
                    .collect(Collectors.toList());

            if (!newFiles.isEmpty()) {
                attachmentFromEisRepo.saveAll(newFiles); // Используем batch insert
                System.out.println("Добавлено новых файлов." + newFiles.size());
            } else {
                System.out.println("Нет новых файлов для записи.");
            }

            long elapsedTime = (System.currentTimeMillis() - startTime) / 1000;
            System.out.println("Запись завершена. Время: сек. - " + elapsedTime);

        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public void unzipArchives(Path sourceDir, Path targetDir) {
        try {
            System.out.println("Зашли в unzipArchives.");
            if (!Files.isDirectory(sourceDir)) {
                System.out.println("Source directory does not exist: " + sourceDir);
                throw new IllegalArgumentException("Source directory does not exist: " + sourceDir);
            }
            if (!Files.exists(targetDir)) {
                System.out.println("Создаем директорию " + targetDir);
                Files.createDirectories(targetDir);
            }
            System.out.println("Распакоука.");
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(sourceDir, "*.zip")) {
                System.out.println("Зашли в распаковку из директории " + sourceDir);
                for (Path entry : stream) {
                    unzip(entry, targetDir);
                    if (Thread.currentThread().isInterrupted()) {
                        System.out.println("Выполнение потока было прервано.");
                        return;
                    }
                }
            }
        } catch (IOException e) {
            System.out.println(e.getMessage());
            System.out.println("Ошибка при распаковке файлов: " + e.getMessage());
        }
    }

    private void unzip(Path zipFilePath, Path targetDir) throws IOException {
        try (ZipInputStream zis = new ZipInputStream(Files.newInputStream(zipFilePath))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                Path newPath = resolveZipEntry(targetDir, entry);
                if (entry.isDirectory()) {
                    Files.createDirectories(newPath);
                } else {
                    Files.createDirectories(newPath.getParent());
                    try (OutputStream os = Files.newOutputStream(newPath)) {
                        byte[] buffer = new byte[4096];
                        int len;
                        while ((len = zis.read(buffer)) > 0) {
                            os.write(buffer, 0, len);
                        }
                    }
                }
                zis.closeEntry();
            }
        }
    }

    private Path resolveZipEntry(Path targetDir, ZipEntry entry) throws IOException {
        Path newPath = targetDir.resolve(entry.getName()).normalize();
        if (!newPath.startsWith(targetDir)) {
            throw new IOException("Entry is outside of the target dir: " + entry.getName());
        }
        return newPath;
    }

    public static boolean isNumeric(String strNum) {
        if (strNum == null) {
            return false;
        }
        try {
            Long d = Long.parseLong(strNum);
        } catch (NumberFormatException nfe) {
            return false;
        }
        return true;
    }

}
