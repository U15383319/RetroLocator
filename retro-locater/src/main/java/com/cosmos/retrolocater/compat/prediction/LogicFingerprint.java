package com.cosmos.retrolocater.compat.prediction;

import net.minecraft.launchwrapper.Launch;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.IincInsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.LookupSwitchInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.MultiANewArrayInsnNode;
import org.objectweb.asm.tree.TableSwitchInsnNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

import javax.annotation.Nullable;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A short hash of the methods a prediction replays, read from the mod's class files as they are in the jar: if it
 * is the same as for the tested version, the mod still decides the same way, whatever its version number says.
 * Opcodes, constants, jumps and the mod's own member names count; debug information doesn't, and neither do the
 * names of Minecraft's own members, which differ between a development setup and a real installation (classes
 * and descriptors don't). Calls to Minecraft methods a mod class inherits still differ between the two, so the
 * result is compared between real installations only.
 */
final class LogicFingerprint {

    private LogicFingerprint() {
    }

    /**
     * @param methods "pkg.Class#method" (all overloads of that name), in a fixed order
     * @return null if a class or method can't be read
     */
    @Nullable
    static String of(String... methods) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            Map<String, ClassNode> classes = new HashMap<>();
            for (String method : methods) {
                int hash = method.indexOf('#');
                String className = method.substring(0, hash);
                String name = method.substring(hash + 1);
                ClassNode node = classes.get(className);
                if (node == null) {
                    byte[] bytes = Launch.classLoader.getClassBytes(className);
                    if (bytes == null) {
                        return null;
                    }
                    node = new ClassNode();
                    new ClassReader(bytes).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                    classes.put(className, node);
                }
                List<MethodNode> matching = new ArrayList<>();
                for (MethodNode candidate : node.methods) {
                    if (candidate.name.equals(name)) {
                        matching.add(candidate);
                    }
                }
                if (matching.isEmpty()) {
                    return null;
                }
                matching.sort(Comparator.comparing(candidate -> candidate.desc));
                for (MethodNode candidate : matching) {
                    update(digest, method + candidate.desc);
                    update(digest, candidate);
                }
            }
            StringBuilder hex = new StringBuilder();
            for (byte b : digest.digest()) {
                hex.append(String.format("%02x", b));
            }
            return hex.substring(0, 16);
        } catch (IOException | NoSuchAlgorithmException | RuntimeException e) {
            return null;
        }
    }

    private static void update(MessageDigest digest, MethodNode method) {
        Map<LabelNode, Integer> labels = new HashMap<>();
        int index = 0;
        for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn instanceof LabelNode) {
                labels.put((LabelNode) insn, index);
            } else if (insn.getOpcode() >= 0) {
                index++;
            }
        }
        StringBuilder text = new StringBuilder();
        for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() < 0) {
                // Labels, line numbers and frames
                continue;
            }
            text.append(insn.getOpcode());
            if (insn instanceof FieldInsnNode) {
                FieldInsnNode field = (FieldInsnNode) insn;
                text.append(' ').append(field.owner).append(' ').append(memberName(field.owner, field.name)).append(' ').append(field.desc);
            } else if (insn instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) insn;
                text.append(' ').append(call.owner).append(' ').append(memberName(call.owner, call.name)).append(' ').append(call.desc);
            } else if (insn instanceof TypeInsnNode) {
                text.append(' ').append(((TypeInsnNode) insn).desc);
            } else if (insn instanceof LdcInsnNode) {
                text.append(' ').append(((LdcInsnNode) insn).cst);
            } else if (insn instanceof IntInsnNode) {
                text.append(' ').append(((IntInsnNode) insn).operand);
            } else if (insn instanceof VarInsnNode) {
                text.append(' ').append(((VarInsnNode) insn).var);
            } else if (insn instanceof IincInsnNode) {
                text.append(' ').append(((IincInsnNode) insn).var).append(' ').append(((IincInsnNode) insn).incr);
            } else if (insn instanceof JumpInsnNode) {
                text.append(' ').append(labels.get(((JumpInsnNode) insn).label));
            } else if (insn instanceof TableSwitchInsnNode) {
                TableSwitchInsnNode table = (TableSwitchInsnNode) insn;
                text.append(' ').append(table.min).append(' ').append(table.max).append(' ').append(labels.get(table.dflt));
                table.labels.forEach(label -> text.append(' ').append(labels.get(label)));
            } else if (insn instanceof LookupSwitchInsnNode) {
                LookupSwitchInsnNode lookup = (LookupSwitchInsnNode) insn;
                text.append(' ').append(lookup.keys).append(' ').append(labels.get(lookup.dflt));
                lookup.labels.forEach(label -> text.append(' ').append(labels.get(label)));
            } else if (insn instanceof InvokeDynamicInsnNode) {
                InvokeDynamicInsnNode dynamic = (InvokeDynamicInsnNode) insn;
                text.append(' ').append(dynamic.name).append(' ').append(dynamic.desc);
            } else if (insn instanceof MultiANewArrayInsnNode) {
                text.append(' ').append(((MultiANewArrayInsnNode) insn).desc).append(' ').append(((MultiANewArrayInsnNode) insn).dims);
            }
            text.append(';');
        }
        update(digest, text.toString());
    }

    /**
     * Minecraft's own members are renamed between environments, also when reached through a mod's subclass;
     * everything else keeps its name
     */
    private static String memberName(String owner, String name) {
        return owner.startsWith("net/minecraft/") || name.startsWith("func_") || name.startsWith("field_") ? "" : name;
    }

    private static void update(MessageDigest digest, String text) {
        digest.update(text.getBytes(StandardCharsets.UTF_8));
        digest.update((byte) 0);
    }

}
