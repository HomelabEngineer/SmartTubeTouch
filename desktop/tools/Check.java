import org.objectweb.asm.*;
import java.io.*;
import java.util.*;
import java.util.jar.*;

/** Lists the Android methods that SmartTube's code calls and the stand-ins don't have. Usage: Check core.jar shims-dir [prefix] */
public class Check {
    static final Map<String, Set<String>> MEMBERS = new HashMap<>();
    static final Map<String, String[]> PARENTS = new HashMap<>();

    static void index(byte[] code) {
        ClassReader r = new ClassReader(code);
        Set<String> members = new HashSet<>();
        List<String> parents = new ArrayList<>(Arrays.asList(r.getInterfaces()));
        if (r.getSuperName() != null) parents.add(r.getSuperName());
        PARENTS.put(r.getClassName(), parents.toArray(new String[0]));
        MEMBERS.put(r.getClassName(), members);
        r.accept(new ClassVisitor(Opcodes.ASM9) {
            @Override public MethodVisitor visitMethod(int a, String n, String d, String s, String[] e) { members.add(n + d); return null; }
            @Override public FieldVisitor visitField(int a, String n, String d, String s, Object v) { members.add(n + ":" + d); return null; }
        }, ClassReader.SKIP_CODE);
    }

    static boolean has(String type, String member) {
        Set<String> m = MEMBERS.get(type);
        if (m == null) return type.startsWith("java"); // checked by the JDK itself
        if (m.contains(member)) return true;
        for (String p : PARENTS.get(type)) if (!p.equals("java/lang/Object") && has(p, member)) return true;
        return Arrays.asList("<init>()V", "toString()Ljava/lang/String;", "hashCode()I", "equals(Ljava/lang/Object;)Z", "getClass()Ljava/lang/Class;").contains(member) && !member.startsWith("<");
    }

    public static void main(String[] args) throws Exception {
        String prefix = args.length > 2 ? args[2] : "com/liskovsoft/";
        List<byte[]> code = new ArrayList<>();
        try (JarFile jar = new JarFile(args[0])) {
            for (JarEntry e : Collections.list(jar.entries())) {
                if (!e.getName().endsWith(".class")) continue;
                byte[] b = jar.getInputStream(e).readAllBytes();
                index(b);
                if (e.getName().startsWith(prefix)) code.add(b);
            }
        }
        Deque<File> dirs = new ArrayDeque<>(Collections.singleton(new File(args[1])));
        while (!dirs.isEmpty()) for (File f : dirs.pop().listFiles()) if (f.isDirectory()) dirs.add(f); else if (f.getName().endsWith(".class")) index(java.nio.file.Files.readAllBytes(f.toPath()));
        TreeMap<String, TreeSet<String>> missing = new TreeMap<>();
        for (byte[] b : code) {
            ClassReader r = new ClassReader(b);
            r.accept(new ClassVisitor(Opcodes.ASM9) {
                @Override public MethodVisitor visitMethod(int a, String mn, String d, String s, String[] e) {
                    return new MethodVisitor(Opcodes.ASM9) {
                        void ref(String owner, String member) {
                            if ((owner.startsWith("android") || !MEMBERS.containsKey(owner) && !owner.startsWith("java") && !owner.startsWith("[") && !owner.startsWith("sun")) && !has(owner, member))
                                missing.computeIfAbsent(owner + "." + member, k -> new TreeSet<>()).add(r.getClassName().replaceAll(".*/", "") + "." + mn);
                        }
                        @Override public void visitMethodInsn(int o, String owner, String n, String de, boolean i) { ref(owner, n + de); }
                        @Override public void visitFieldInsn(int o, String owner, String n, String de) { ref(owner, n + ":" + de); }
                    };
                }
            }, 0);
        }
        missing.forEach((k, v) -> System.out.println(k + "  <- " + v));
    }
}
