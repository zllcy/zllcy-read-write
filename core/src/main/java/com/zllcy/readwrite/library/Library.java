package com.zllcy.readwrite.library;

import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;

public final class Library {
    public record Book(String name, URI uri, String title, String author, String cover) {
        public Book(String name, URI uri) {
            this(name, uri, name.substring(0, name.lastIndexOf('.')), "", "");
        }
        public String type() { return name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT); }
    }

    private static final Set<String> TYPES = Set.of("txt","epub","mobi","pdf","azw3");
    private final URI root;
    private final String auth;
    private final String account;
    private final Map<URI,String> versions = new HashMap<>();
    private final HttpClient http;
    private final Map<URI, Book> books = new LinkedHashMap<>();
    private final Map<String,URI> covers = new HashMap<>();

    public Library(String address, String folder, String user, String password) throws Exception {
        URI base = URI.create(address.strip());
        if (base.getHost() == null || base.getUserInfo() != null || base.getQuery() != null ||
                base.getFragment() != null || !Set.of("http","https").contains(base.getScheme()))
            throw new IOException("请输入有效的 HTTP(S) 服务地址");
        String path = (base.getPath() + "/" + folder.strip() + "/").replaceAll("/+", "/");
        root = new URI(base.getScheme(), base.getAuthority(), path, null, null).normalize();
        account = user;
        auth = user.isBlank() ? null : "Basic " + Base64.getEncoder().encodeToString(
                (user + ":" + password).getBytes(StandardCharsets.UTF_8));
        http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    private static void add(Map<URI,Book> index, URI uri, String name) {
        int dot = name.lastIndexOf('.');
        if (dot > 0 && TYPES.contains(name.substring(dot + 1).toLowerCase(Locale.ROOT)))
            index.put(uri, new Book(name, uri));
    }

    public static List<String> directories(String paths) {
        return paths.lines().map(String::strip).filter(s -> !s.isEmpty()).distinct().toList();
    }

    public record Scan(List<Book> books, Map<URI,Library> clients, List<String> errors) {}

    public record Snapshot(long time, List<Book> local, Scan remote) {}

    public static void saveIndex(Path file, String source, long time, List<Book> local, Scan remote) throws IOException {
        Files.createDirectories(file.getParent());
        Path temp=Files.createTempFile(file.getParent(),"shelf-", ".tmp");
        try {
            try (var out=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(temp)))) {
                out.writeUTF("shelf-1");
                out.writeUTF(source);
                out.writeLong(time);
                out.writeInt(local.size());
                for (Book b:local) {
                    out.writeUTF(b.uri().toString());
                    out.writeUTF(b.name());
                    out.writeUTF(b.title());
                    out.writeUTF(b.author());
                    out.writeUTF(b.cover());
                }
                out.writeInt(remote.books().size());
                for (Book b:remote.books()) {
                    Library client=remote.clients().get(b.uri());
                    out.writeUTF(client.root.toString());
                    out.writeUTF(b.uri().toString());
                    out.writeUTF(client.versions.get(b.uri()));
                    URI image=client.sidecar(b);
                    out.writeBoolean(image!=null);
                    if (image!=null) {
                        out.writeUTF(image.toString());
                        out.writeUTF(client.versions.get(image));
                    }
                }
            }
            Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
        } finally { Files.deleteIfExists(temp); }
    }

    public static Snapshot loadIndex(Path file,String source,String address,String paths,String user,String password)
            throws Exception {
        try (var in=new DataInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            if (!in.readUTF().equals("shelf-1") || !in.readUTF().equals(source)) return null;
            long time=in.readLong();
            List<Book> local=new ArrayList<>(), remote=new ArrayList<>();
            for (int n=indexSize(in);n>0;n--) {
                URI uri=URI.create(in.readUTF());
                Path.of(uri);
                local.add(new Book(in.readUTF(),uri,in.readUTF(),in.readUTF(),in.readUTF()));
            }
            Map<URI,Library> roots=new HashMap<>(), clients=new HashMap<>();
            if (!address.isBlank()) {
                List<String> folders=directories(paths);
                if (folders.isEmpty()) folders=List.of("");
                for (String folder:folders) {
                    Library client=new Library(address,folder,user,password);
                    roots.put(client.root,client);
                }
            }
            for (int n=indexSize(in);n>0;n--) {
                Library client=roots.get(URI.create(in.readUTF()));
                URI uri=URI.create(in.readUTF());
                if (client==null || !client.allowed(uri)) throw new IOException("书源已变化");
                String path=uri.getPath();
                add(client.books,uri,path.substring(path.lastIndexOf('/')+1));
                remote.add(Objects.requireNonNull(client.books.get(uri)));
                clients.put(uri,client);
                client.versions.put(uri,in.readUTF());
                if (in.readBoolean()) {
                    URI image=URI.create(in.readUTF());
                    if (!client.allowed(image)) throw new IOException("封面路径无效");
                    client.covers.put(path.substring(0,path.lastIndexOf('.')),image);
                    client.versions.put(image,in.readUTF());
                }
            }
            return new Snapshot(time,List.copyOf(local),new Scan(List.copyOf(remote),Map.copyOf(clients),List.of()));
        }
    }

    private static int indexSize(DataInputStream in) throws IOException {
        int size=in.readInt();
        if (size<0) throw new IOException("书架缓存无效");
        return size;
    }

    public static Scan scanLocal(String paths) throws InterruptedIOException {
        Map<Path,Book> index = new LinkedHashMap<>();
        List<String> errors = new ArrayList<>();
        Set<Path> scanned = new HashSet<>();
        for (String path : directories(paths)) {
            if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
            try {
                Path root = Path.of(path).toAbsolutePath().normalize();
                if (scanned.stream().anyMatch(root::startsWith)) continue;
                for (Book book : local(root)) index.putIfAbsent(Path.of(book.uri()),book);
                scanned.add(root);
            } catch (InterruptedIOException ex) {
                throw ex;
            } catch (IOException | UncheckedIOException | InvalidPathException | SecurityException ex) {
                errors.add(path + " · " + ex.getMessage());
            }
        }
        return new Scan(List.copyOf(index.values()),Map.of(),List.copyOf(errors));
    }

    public static Scan scanRemote(String address, String paths, String user, String password,
                                  boolean testOnly) throws InterruptedException {
        List<String> roots = directories(paths);
        if (roots.isEmpty()) roots = List.of("");
        Map<URI,Book> index = new LinkedHashMap<>();
        Map<URI,Library> clients = new HashMap<>();
        List<String> errors = new ArrayList<>();
        for (String path : roots) {
            if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
            try {
                Library client = new Library(address,path,user,password);
                for (Book book : client.scan(testOnly)) {
                    index.putIfAbsent(book.uri(),book);
                    clients.putIfAbsent(book.uri(),client);
                }
            } catch (InterruptedException ex) {
                throw ex;
            } catch (Exception ex) {
                errors.add((path.isEmpty()?"/":path) + " · " + ex.getMessage());
            }
        }
        return new Scan(List.copyOf(index.values()),Map.copyOf(clients),List.copyOf(errors));
    }

    public static List<Book> local(Path folder) throws IOException {
        if (!Files.isDirectory(folder)) throw new IOException("本地目录不存在");
        Map<URI,Book> index = new LinkedHashMap<>();
        try (var paths = Files.walk(folder)) {
            var it = paths.iterator();
            while (it.hasNext()) {
                if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
                Path file = it.next();
                if (Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
                    add(index, file.toUri(), file.getFileName().toString());
                    index.computeIfPresent(file.toUri(), (uri, book) ->
                            book.type().equals("epub") ? BookText.describe(file, book) : book);
                }
            }
        }
        return List.copyOf(index.values());
    }

    static Document xml(byte[] bytes) throws Exception {
        var factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        return factory.newDocumentBuilder().parse(new ByteArrayInputStream(bytes));
    }

    private boolean allowed(URI u) {
        return root.getScheme().equalsIgnoreCase(u.getScheme()) &&
                root.getAuthority().equalsIgnoreCase(u.getAuthority()) && u.getQuery() == null &&
                u.getFragment() == null && u.getPath().startsWith(root.getPath()) &&
                !u.getPath().contains("\\") && !Arrays.asList(u.getPath().split("/")).contains("..");
    }

    private HttpRequest.Builder builder(URI uri) throws IOException {
        if (!allowed(uri)) throw new IOException("路径超出 WebDAV 根目录");
        var builder = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(90));
        if (auth != null) builder.header("Authorization", auth);
        return builder;
    }

    public HttpResponse<InputStream> range(Book book,long start,long end) throws IOException {
        if (!book.equals(books.get(book.uri()))) throw new IOException("请重新刮削书架");
        var request=builder(book.uri()).header("Range","bytes="+start+"-"+end)
                .header("Accept-Encoding","identity").build();
        try {
            return http.send(request,HttpResponse.BodyHandlers.ofInputStream());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new InterruptedIOException();
        }
    }

    private InputStream request(URI uri, boolean list) throws Exception {
        var builder = builder(uri);
        if (list) builder.header("Depth","1").header("Content-Type","application/xml")
                .method("PROPFIND", HttpRequest.BodyPublishers.ofString(
                    "<propfind xmlns=\"DAV:\"><prop><resourcetype/><getetag/><getlastmodified/><getcontentlength/></prop></propfind>"));
        var response = http.send(builder.build(), HttpResponse.BodyHandlers.ofInputStream());
        int status = response.statusCode();
        if (status != 200 && !(list && status == 207)) {
            response.body().close();
            throw new IOException("WebDAV HTTP " + status);
        }
        return response.body();
    }

    private byte[] smallResponse(URI uri, boolean list) throws Exception {
        try (var in = request(uri,list)) {
            int limit = 8 * 1024 * 1024;
            byte[] data = in.readNBytes(limit + 1);
            if (data.length > limit) throw new IOException("WebDAV 响应过大");
            return data;
        }
    }

    public List<Book> scan(boolean testOnly) throws Exception {
        books.clear();
        covers.clear();
        versions.clear();
        Queue<URI> pending = new ArrayDeque<>();
        Set<URI> seen = new HashSet<>();
        pending.add(root);
        while (!pending.isEmpty()) {
            URI dir = pending.remove();
            if (!seen.add(dir)) continue;
            if (seen.size() > 10000) throw new IOException("目录数量超过限制");
            var doc = xml(smallResponse(dir, true));
            var nodes = doc.getElementsByTagNameNS("DAV:", "response");
            if (nodes.getLength() == 0) throw new IOException("未收到有效的 WebDAV 目录");
            for (int i = 0; i < nodes.getLength(); i++) {
                Element e = (Element) nodes.item(i);
                Node href = e.getElementsByTagNameNS("DAV:", "href").item(0);
                if (href == null) continue;
                URI u = dir.resolve(href.getTextContent().strip().replace(" ", "%20")).normalize();
                if (!allowed(u) || u.equals(dir)) continue;
                if (e.getElementsByTagNameNS("DAV:", "collection").getLength() > 0) {
                    if (!testOnly) pending.add(u.getPath().endsWith("/") ? u : URI.create(u + "/"));
                } else {
                    String path = u.getPath();
                    versions.put(u,property(e,"getetag")+"|"+property(e,"getlastmodified")+"|"+property(e,"getcontentlength"));
                    int dot=path.lastIndexOf('.');
                    if (dot>path.lastIndexOf('/') && Set.of("jpg","jpeg","png").contains(
                            path.substring(dot+1).toLowerCase(Locale.ROOT)))
                        covers.putIfAbsent(path.substring(0,dot),u);
                    add(books, u, path.substring(path.lastIndexOf('/') + 1));
                }
            }
        }
        return List.copyOf(books.values());
    }

    private static String property(Element e,String key) {
        Node node=e.getElementsByTagNameNS("DAV:",key).item(0);
        return node==null?"":node.getTextContent().strip();
    }

    private URI sidecar(Book book) {
        String path=book.uri().getPath();
        return covers.get(path.substring(0,path.lastIndexOf('.')));
    }

    public String coverIdentity(Book book) {
        return account+"\n"+book.uri().toASCIIString();
    }

    public String coverVersion(Book book) {
        URI image=sidecar(book);
        return versions.get(book.uri())+"\n"+(image==null?"":image+"\n"+versions.get(image));
    }

    public boolean weakVersion(Book book) {
        URI image=sidecar(book);
        return versions.get(book.uri()).startsWith("||") ||
                (image!=null && versions.get(image).startsWith("||"));
    }

    public byte[] coverImage(Book book) throws Exception {
        if (!book.equals(books.get(book.uri()))) throw new IOException("请重新刮削书架");
        URI image=sidecar(book);
        return image==null ? null : smallResponse(image,false);
    }

    public Path download(Book book) throws Exception {
        if (!book.equals(books.get(book.uri()))) throw new IOException("请重新刮削书架");
        Path file = Files.createTempFile("zllcy-book-", "." + book.type());
        try (var in=request(book.uri(),false); var out=Files.newOutputStream(file)) {
            byte[] buffer=new byte[65536];
            FileStore store=Files.getFileStore(file);
            long remaining=0;
            for(int count;(count=in.read(buffer))!=-1;) {
                if(Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
                if(remaining<count) {
                    remaining=Math.min(store.getUsableSpace(),8L*1024*1024);
                    if(remaining<count) throw new IOException("临时目录磁盘空间不足，无法下载 WebDAV 文件");
                }
                out.write(buffer,0,count);
                remaining-=count;
            }
        } catch(Exception ex) {
            Files.deleteIfExists(file);
            throw ex;
        }
        file.toFile().deleteOnExit();
        return file;
    }
}
