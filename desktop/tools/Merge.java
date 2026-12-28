import org.jf.dexlib2.*;
import org.jf.dexlib2.iface.*;
import org.jf.dexlib2.iface.Field;
import org.jf.dexlib2.iface.Method;
import org.jf.dexlib2.iface.reference.*;
import org.jf.dexlib2.iface.value.*;
import org.objectweb.asm.*;

import java.io.*;
import java.util.*;
import java.util.jar.*;

/**
 * Makes core.jar: the YouTube code of SmartTube and the libraries that it uses.<br/>
 * enjarify converts the code only. The annotations and generic types (needed by Retrofit) are restored here from the APK.<br/>
 * Usage: Merge smarttube.apk enjarified.jar core.jar
 */
public class Merge {
    private static final String[] KEEP = {"com/liskovsoft/youtubeapi/", "com/liskovsoft/googlecommon/", "com/liskovsoft/googleapi/",
            "com/liskovsoft/mediaserviceinterfaces/", "com/liskovsoft/sharedutils/", "kotlin/", "kotlinx/coroutines/", "okhttp3/", "okio/",
            "retrofit2/", "com/google/gson/", "com/jayway/", "net/minidev/", "org/slf4j/", "io/reactivex/", "org/reactivestreams/",
            "com/florianingerl/", "com/grack/", "org/brotli/", "org/xbill/", "com/jakewharton/disklrucache/", "org/apache/commons/io/",
            "androidx/annotation/", "androidx/core/", "androidx/preference/PreferenceManager", "androidx/collection/", "com/localebro/",
            "com/google/net/cronet/", "org/chromium/net/", "com/eclipsesource/v8/"};
    private static final String[] KEEP_FILES = {"assets/nsigsolver/", "assets/potokennp2/", "okhttp3/", "kotlin/"};

    static boolean starts(String name, String[] prefixes) {
        for (String p : prefixes) if (name.startsWith(p)) return true;
        return false;
    }

    static String in(String d) { return d.substring(1, d.length() - 1); }

    static EncodedValue system(Set<? extends Annotation> set, String type, String element) {
        for (Annotation a : set)
            if (a.getType().equals("Ldalvik/annotation/" + type + ";"))
                for (AnnotationElement e : a.getElements()) if (e.getName().equals(element)) return e.getValue();
        return null;
    }

    static String signature(Set<? extends Annotation> set) {
        EncodedValue v = system(set, "Signature", "value");
        if (v == null) return null;
        StringBuilder b = new StringBuilder();
        for (EncodedValue e : ((ArrayEncodedValue) v).getValue()) b.append(((StringEncodedValue) e).getValue());
        return b.toString();
    }

    static void write(AnnotationVisitor v, String name, EncodedValue e) {
        switch (e.getValueType()) {
            case ValueType.INT: v.visit(name, ((IntEncodedValue) e).getValue()); break;
            case ValueType.LONG: v.visit(name, ((LongEncodedValue) e).getValue()); break;
            case ValueType.FLOAT: v.visit(name, ((FloatEncodedValue) e).getValue()); break;
            case ValueType.DOUBLE: v.visit(name, ((DoubleEncodedValue) e).getValue()); break;
            case ValueType.STRING: v.visit(name, ((StringEncodedValue) e).getValue()); break;
            case ValueType.BOOLEAN: v.visit(name, ((BooleanEncodedValue) e).getValue()); break;
            case ValueType.BYTE: v.visit(name, ((ByteEncodedValue) e).getValue()); break;
            case ValueType.SHORT: v.visit(name, ((ShortEncodedValue) e).getValue()); break;
            case ValueType.CHAR: v.visit(name, ((CharEncodedValue) e).getValue()); break;
            case ValueType.TYPE: v.visit(name, Type.getType(((TypeEncodedValue) e).getValue())); break;
            case ValueType.ENUM: { FieldReference f = ((EnumEncodedValue) e).getValue(); v.visitEnum(name, f.getType(), f.getName()); break; }
            case ValueType.ARRAY: { AnnotationVisitor a = v.visitArray(name); for (EncodedValue i : ((ArrayEncodedValue) e).getValue()) write(a, null, i); a.visitEnd(); break; }
            case ValueType.ANNOTATION: { AnnotationEncodedValue a = (AnnotationEncodedValue) e; AnnotationVisitor n = v.visitAnnotation(name, a.getType()); for (AnnotationElement i : a.getElements()) write(n, i.getName(), i.getValue()); n.visitEnd(); break; }
        }
    }

    interface Target { AnnotationVisitor visit(String type); }

    static void annotations(Set<? extends Annotation> set, Target target) {
        for (Annotation a : set) {
            if (a.getVisibility() != AnnotationVisibility.RUNTIME) continue;
            AnnotationVisitor v = target.visit(a.getType());
            for (AnnotationElement e : a.getElements()) write(v, e.getName(), e.getValue());
            v.visitEnd();
        }
    }

    static String descriptor(MethodReference m) {
        StringBuilder s = new StringBuilder("(");
        for (CharSequence p : m.getParameterTypes()) s.append(p);
        return s.append(")").append(m.getReturnType()).toString();
    }

    public static void main(String[] args) throws Exception {
        MultiDexContainer<? extends DexFile> dex = DexFileFactory.loadDexContainer(new File(args[0]), org.jf.dexlib2.Opcodes.getDefault());
        Map<String, ClassDef> all = new HashMap<>();
        for (String n : dex.getDexEntryNames()) for (ClassDef d : dex.getEntry(n).getDexFile().getClasses()) all.putIfAbsent(d.getType(), d);
        Map<String, List<ClassDef>> kids = new HashMap<>();
        for (ClassDef d : all.values()) {
            EncodedValue o = system(d.getAnnotations(), "EnclosingClass", "value");
            if (o != null) kids.computeIfAbsent(((TypeEncodedValue) o).getValue(), k -> new ArrayList<>()).add(d);
        }

        int count = 0;
        try (JarFile jar = new JarFile(args[1]); JarFile apk = new JarFile(args[0]); JarOutputStream out = new JarOutputStream(new FileOutputStream(args[2]))) {
            for (JarEntry entry : Collections.list(jar.entries())) {
                String name = entry.getName();
                if (!name.endsWith(".class") || !starts(name, KEEP)) continue;
                byte[] code = jar.getInputStream(entry).readAllBytes();
                ClassDef d = all.get("L" + name.substring(0, name.length() - 6) + ";");
                out.putNextEntry(new JarEntry(name));
                out.write(d != null ? restore(code, d, all, kids) : code);
                count++;
            }
            for (JarEntry entry : Collections.list(apk.entries())) {
                if (entry.isDirectory() || !starts(entry.getName(), KEEP_FILES)) continue;
                out.putNextEntry(new JarEntry(entry.getName()));
                out.write(apk.getInputStream(entry).readAllBytes());
            }
        }
        System.out.println(count + " classes");
        if (count < 5000) throw new IllegalStateException("Too few classes, the APK is different from expected");
    }

    static byte[] restore(byte[] code, ClassDef d, Map<String, ClassDef> all, Map<String, List<ClassDef>> kids) {
        Map<String, Method> methods = new HashMap<>();
        Map<String, Field> fields = new HashMap<>();
        for (Method m : d.getMethods()) methods.put(m.getName() + descriptor(m), m);
        for (Field f : d.getFields()) fields.put(f.getName() + ":" + f.getType(), f);
        Map<String, EncodedValue> defaults = new HashMap<>();
        for (Annotation a : d.getAnnotations())
            if (a.getType().equals("Ldalvik/annotation/AnnotationDefault;"))
                for (AnnotationElement e : a.getElements())
                    for (AnnotationElement i : ((AnnotationEncodedValue) e.getValue()).getElements()) defaults.put(i.getName(), i.getValue());

        ClassReader reader = new ClassReader(code);
        ClassWriter writer = new ClassWriter(0);
        reader.accept(new ClassVisitor(org.objectweb.asm.Opcodes.ASM9, writer) {
            @Override
            public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                super.visit(version, access, name, signature(d.getAnnotations()), superName, interfaces);
                EncodedValue em = system(d.getAnnotations(), "EnclosingMethod", "value");
                if (em != null) {
                    MethodReference m = ((MethodEncodedValue) em).getValue();
                    super.visitOuterClass(in(m.getDefiningClass()), m.getName(), descriptor(m));
                } else {
                    EncodedValue ec = system(d.getAnnotations(), "EnclosingClass", "value");
                    EncodedValue inner = system(d.getAnnotations(), "InnerClass", "name");
                    if (ec != null && !(inner instanceof StringEncodedValue)) super.visitOuterClass(in(((TypeEncodedValue) ec).getValue()), null, null);
                }
                annotations(d.getAnnotations(), t -> super.visitAnnotation(t, true));

                Set<ClassDef> inners = new LinkedHashSet<>(kids.getOrDefault(d.getType(), Collections.emptyList()));
                for (ClassDef x = d; x != null; ) {
                    if (system(x.getAnnotations(), "InnerClass", "accessFlags") == null) break;
                    inners.add(x);
                    EncodedValue o = system(x.getAnnotations(), "EnclosingClass", "value");
                    x = o != null ? all.get(((TypeEncodedValue) o).getValue()) : null;
                }
                for (ClassDef k : inners) {
                    EncodedValue flags = system(k.getAnnotations(), "InnerClass", "accessFlags");
                    EncodedValue n = system(k.getAnnotations(), "InnerClass", "name");
                    EncodedValue o = system(k.getAnnotations(), "EnclosingClass", "value");
                    if (flags == null) continue;
                    boolean isNamed = n instanceof StringEncodedValue && o != null;
                    super.visitInnerClass(in(k.getType()), isNamed ? in(((TypeEncodedValue) o).getValue()) : null,
                            isNamed ? ((StringEncodedValue) n).getValue() : null, ((IntEncodedValue) flags).getValue());
                }
            }

            @Override
            public FieldVisitor visitField(int access, String name, String desc, String signature, Object value) {
                Field f = fields.get(name + ":" + desc);
                FieldVisitor v = super.visitField(access, name, desc, f != null ? signature(f.getAnnotations()) : signature, value);
                if (f != null) annotations(f.getAnnotations(), t -> v.visitAnnotation(t, true));
                return v;
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                Method m = methods.get(name + desc);
                if (m == null) return super.visitMethod(access, name, desc, signature, exceptions);
                EncodedValue th = system(m.getAnnotations(), "Throws", "value");
                String[] ex = th == null ? exceptions : ((ArrayEncodedValue) th).getValue().stream().map(e -> in(((TypeEncodedValue) e).getValue())).toArray(String[]::new);
                MethodVisitor v = super.visitMethod(access, name, desc, signature(m.getAnnotations()), ex);
                if (defaults.containsKey(name)) {
                    AnnotationVisitor a = v.visitAnnotationDefault();
                    write(a, null, defaults.get(name));
                    a.visitEnd();
                }
                annotations(m.getAnnotations(), t -> v.visitAnnotation(t, true));
                int i = 0;
                for (MethodParameter p : m.getParameters()) {
                    int index = i++;
                    annotations(p.getAnnotations(), t -> v.visitParameterAnnotation(index, t, true));
                }
                return v;
            }
        }, 0);
        return writer.toByteArray();
    }
}
