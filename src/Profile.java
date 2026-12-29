package app.syncshelf.android;

import static java.nio.charset.StandardCharsets.UTF_8;

import android.security.keystore.*;
import java.io.*;
import java.nio.file.Files;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import javax.xml.parsers.*;
import javax.xml.transform.*;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.*;

// Keep the provisioned profile immutable. Only the disposable engine copy changes mode.
final class Profile {
  String api, peer, device;

  private static byte[] decrypt(byte[] bytes, java.security.Key key) throws Exception {
    Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
    c.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, bytes, 0, 12));
    return c.doFinal(bytes, 12, bytes.length - 12);
  }

  private static java.security.Key profileKey() throws Exception {
    KeyStore store = KeyStore.getInstance("AndroidKeyStore");
    store.load(null);
    return store.getKey("syncshelf.profile", null);
  }

  static String seal(File home, String id, String password) throws Exception {
    new Profile().config(home);
    Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
    cipher.init(Cipher.ENCRYPT_MODE, profileKey());
    cipher.updateAAD(id.getBytes(UTF_8));
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    out.write(cipher.getIV());
    out.write(cipher.doFinal(password.getBytes(UTF_8)));
    return android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP);
  }

  private String open(SyncPlan plan) throws Exception {
    byte[] data = android.util.Base64.decode(plan.secret, android.util.Base64.NO_WRAP);
    Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
    cipher.init(Cipher.DECRYPT_MODE, profileKey(), new GCMParameterSpec(128, data, 0, 12));
    cipher.updateAAD(plan.id.getBytes(UTF_8));
    return new String(cipher.doFinal(data, 12, data.length - 12), UTF_8);
  }

  private byte[] config(File home) throws Exception {
    File source = new File(home, "config.xml"), sealed = new File(home, "profile.gcm");
    KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
    ks.load(null);
    String alias = "syncshelf.profile";
    if (!ks.containsAlias(alias) && !sealed.exists()) {
      KeyGenerator kg = KeyGenerator.getInstance("AES", "AndroidKeyStore");
      kg.init(
          new KeyGenParameterSpec.Builder(
                  alias, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
              .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
              .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
              .build());
      kg.generateKey();
    }
    java.security.Key key = ks.getKey(alias, null);
    if (!sealed.exists()) {
      byte[] original = Files.readAllBytes(source.toPath());
      Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
      c.init(Cipher.ENCRYPT_MODE, key);
      File tmp = new File(home, "profile.tmp");
      try (FileOutputStream out = new FileOutputStream(tmp)) {
        out.write(c.getIV());
        out.write(c.doFinal(original));
        out.getFD().sync();
      }
      if (!java.util.Arrays.equals(original, decrypt(Files.readAllBytes(tmp.toPath()), key))
          || !tmp.renameTo(sealed)) throw new IOException();
    }
    byte[] bytes = decrypt(Files.readAllBytes(sealed.toPath()), key);
    Files.deleteIfExists(source.toPath());
    return bytes;
  }

  String localID(File home) throws Exception {
    Document doc =
        DocumentBuilderFactory.newInstance()
            .newDocumentBuilder()
            .parse(new ByteArrayInputStream(config(home)));
    return ((Element) doc.getElementsByTagName("device").item(0)).getAttribute("id");
  }

  void generate(android.content.Context ctx) throws Exception {
    File home = ctx.getFilesDir();
    if (!new File(home, "profile.gcm").exists() && !new File(home, "config.xml").exists()) {
      ProcessBuilder b =
          new ProcessBuilder(
              ctx.getApplicationInfo().nativeLibraryDir + "/libsyncthingnative.so",
              "generate",
              "--home=" + home,
              "--no-port-probing");
      b.environment().put("HOME", home.toString());
      b.environment().put("TMPDIR", ctx.getCacheDir().toString());
      Process p =
          b.redirectErrorStream(true)
              .redirectOutput(new File(ctx.getCacheDir(), "init.log"))
              .start();
      if (!p.waitFor(30, java.util.concurrent.TimeUnit.SECONDS)) {
        p.destroyForcibly();
        throw new IOException();
      }
      if (p.exitValue() != 0) throw new IOException();
    }
    localID(home);
  }

  static String normalize(String raw) {
    String digits = raw.toUpperCase(java.util.Locale.ROOT).replaceAll("[-\\s]", "");
    if (digits.matches("[A-Z2-7]{56}")) {
      String alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
      for (int start = 0; start < 56; start += 14) {
        int total = 0;
        for (int j = 0; j < 13; j++) {
          int n = alphabet.indexOf(digits.charAt(start + j)) * (1 + j % 2);
          total += n / 32 + n % 32;
        }
        if ((total + alphabet.indexOf(digits.charAt(start + 13))) % 32 != 0)
          throw new IllegalArgumentException("Device ID checksum failed. Copy it again.");
      }
      return digits.replaceAll("(.{7})(?!$)", "$1-");
    }
    throw new IllegalArgumentException("Paste the full Syncthing device ID.");
  }

  void prepare(
      android.content.Context ctx,
      File home,
      File runtime,
      File root,
      String mode,
      boolean persistent,
      SyncPlan plan)
      throws Exception {
    runtime.mkdirs();
    Document doc =
        DocumentBuilderFactory.newInstance()
            .newDocumentBuilder()
            .parse(new ByteArrayInputStream(config(home)));
    Element top = doc.getDocumentElement();
    Element own = (Element) doc.getElementsByTagName("device").item(0);
    device = own.getAttribute("id");
    android.content.SharedPreferences settings = ctx.getSharedPreferences("server", 0);
    peer = normalize(settings.getString("id", ""));
    if (device.equals(peer)) throw new IOException("Cannot pair with this device");
    Element other = (Element) own.cloneNode(true);
    other.setAttribute("id", peer);
    other.setAttribute("name", "Server");
    other.setAttribute("untrusted", Boolean.toString(!plan.plain));
    String address = settings.getString("address", "dynamic");
    other.getElementsByTagName("address").item(0).setTextContent(address);
    top.appendChild(other);
    own.setAttribute("name", "SyncShelf");
    Element options = (Element) doc.getElementsByTagName("options").item(0);
    options.getElementsByTagName("urAccepted").item(0).setTextContent("-1");
    if (!address.equals("dynamic")) {
      for (String tag :
          new String[] {
            "globalAnnounceEnabled", "localAnnounceEnabled", "relaysEnabled", "natEnabled"
          }) options.getElementsByTagName(tag).item(0).setTextContent("false");
      NodeList listen = options.getElementsByTagName("listenAddress");
      for (int n = listen.getLength() - 1; n >= 0; n--) options.removeChild(listen.item(n));
      Element bind = doc.createElement("listenAddress");
      bind.setTextContent("tcp://127.0.0.1:0");
      options.appendChild(bind);
    }
    Element defaults = (Element) doc.getElementsByTagName("defaults").item(0);
    Element folder =
        (Element) ((Element) defaults.getElementsByTagName("folder").item(0)).cloneNode(true);
    top.insertBefore(folder, own);
    NodeList peers = folder.getElementsByTagName("device");
    for (int n = peers.getLength() - 1; n >= 0; n--) folder.removeChild(peers.item(n));
    for (String id : new String[] {device, peer}) {
      Element member = doc.createElement("device");
      member.setAttribute("id", id);
      folder.appendChild(member);
      if (id.equals(peer) && !plan.plain) {
        if (plan.secret.isEmpty()) throw new IOException("Missing folder password");
        Element pw = doc.createElement("encryptionPassword");
        pw.setTextContent(open(plan));
        member.appendChild(pw);
      }
    }
    folder.setAttribute("fsWatcherEnabled", "false");
    folder.setAttribute("ignorePerms", "true");
    folder.setAttribute("id", plan.id);
    folder.setAttribute("label", plan.label);
    folder.setAttribute("path", root.toString());
    folder.setAttribute("type", mode);
    if (persistent) {
      folder.setAttribute("rescanIntervalS", "30");
      folder.setAttribute("fsWatcherEnabled", "true");
      folder.setAttribute("ignorePerms", "true");
    }
    api = doc.getElementsByTagName("apikey").item(0).getTextContent();
    Element gui = (Element) doc.getElementsByTagName("gui").item(0);
    gui.getElementsByTagName("address").item(0).setTextContent(home + "/gui.sock");
    for (String name : new String[] {"cert.pem", "key.pem"})
      Files.copy(new File(home, name).toPath(), new File(runtime, name).toPath());
    TransformerFactory.newInstance()
        .newTransformer()
        .transform(new DOMSource(doc), new StreamResult(new File(runtime, "config.xml")));
  }
}
