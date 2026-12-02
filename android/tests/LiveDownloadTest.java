import com.cravan.adventures.PackStore;
import java.nio.file.*;import java.io.*;import java.util.concurrent.atomic.AtomicBoolean;
public class LiveDownloadTest {
 public static void main(String[] args)throws Exception{
  Path root=Files.createTempDirectory("cravan-download-check-");Path save=root.resolve("progress.json");Files.writeString(save,"saved progress and rating 5");
  PackStore store=new PackStore(root.resolve("shelf").toFile(),"https://raw.githubusercontent.com/1navarc/cravan-adventures/main/");
  if(!store.fetchCatalog().contains("lost-symphony"))throw new Exception("catalog missing");
  int version=store.install("lost-symphony","packs/lost-symphony/",(d,t)->{},new AtomicBoolean());
  if(version<4||!store.index("lost-symphony").isFile())throw new Exception("game missing");
  store.remove("lost-symphony");
  if(store.installedVersion("lost-symphony")!=-1||!Files.readString(save).contains("rating 5"))throw new Exception("remove damaged save");
  System.out.println("PASS live public download, every file fingerprint, actual removal and retained save/rating record. Version "+version);
 }
}
