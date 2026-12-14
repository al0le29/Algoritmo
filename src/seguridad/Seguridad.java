package seguridad;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import planificador.Planificador;
public class Seguridad {
    public static final String[] USUARIOS = {"admin", "usuario", "invitado", "externo"}, DERECHOS = {"ENCOLAR", "EJECUTAR"};
    static final SecureRandom azar = new SecureRandom();
    final Map<String, Set<String>> m = new LinkedHashMap<>();
    final List<String> lineas = new ArrayList<>();
    byte[] sal; SecretKey llave; boolean cifrada;
    public Seguridad() { for (String u : USUARIOS) { Set<String> s = new HashSet<>(); for (String d : Planificador.texto("acceso." + u, "").split(",")) s.add(d.trim().toUpperCase()); m.put(u, s); } conceder("admin", "ENCOLAR"); conceder("admin", "EJECUTAR"); conceder("usuario", "ENCOLAR"); conceder("usuario", "EJECUTAR"); }
    public boolean permite(String usuario, String derecho) { Set<String> s = m.get(usuario); return s != null && s.contains(derecho); }
    public void conceder(String usuario, String derecho) { m.computeIfAbsent(usuario, k -> new HashSet<>()).add(derecho); }
    public void revocar(String usuario, String derecho) { Set<String> s = m.get(usuario); if (s != null) s.remove(derecho); }
    static SecretKey derivar(char[] clave, byte[] sal) {
        try { return new SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(new PBEKeySpec(clave, sal, 65536, 256)).getEncoded(), "AES"); } catch (GeneralSecurityException e) { throw new RuntimeException(e); }
    }
    static String aes(String texto, SecretKey k) {
        try {
            byte[] iv = new byte[12]; azar.nextBytes(iv); Cipher c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, k, new GCMParameterSpec(128, iv));
            byte[] ct = c.doFinal(texto.getBytes(StandardCharsets.UTF_8)), todo = new byte[12 + ct.length]; System.arraycopy(iv, 0, todo, 0, 12); System.arraycopy(ct, 0, todo, 12, ct.length);
            return Base64.getEncoder().encodeToString(todo);
        } catch (GeneralSecurityException e) { throw new RuntimeException(e); }
    }
    static String desaes(String b64, SecretKey k) {
        try {
            byte[] todo = Base64.getDecoder().decode(b64); Cipher c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, k, new GCMParameterSpec(128, todo, 0, 12));
            return new String(c.doFinal(todo, 12, todo.length - 12), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) { throw new RuntimeException(e); }
    }
    public synchronized String agregar(String linea) { String s = cifrada ? aes(linea, llave) : linea; lineas.add(s); return s; }
    public synchronized void cifrar(char[] clave) {
        if (cifrada) return;
        sal = new byte[16]; azar.nextBytes(sal); llave = derivar(clave, sal);
        for (int i = 0; i < lineas.size(); i++) lineas.set(i, aes(lineas.get(i), llave));
        cifrada = true;
    }
    public synchronized boolean descifrar(char[] clave) {
        if (!cifrada) return true;
        try {
            SecretKey k = derivar(clave, sal); List<String> plano = new ArrayList<>(); for (String s : lineas) plano.add(desaes(s, k));
            lineas.clear(); lineas.addAll(plano); cifrada = false; llave = null; return true;
        } catch (RuntimeException e) { return false; }
    }
    public synchronized boolean cifrada() { return cifrada; }
    public synchronized void limpiar() { lineas.clear(); }
    public synchronized String texto() { return String.join("\n", lineas); }
}