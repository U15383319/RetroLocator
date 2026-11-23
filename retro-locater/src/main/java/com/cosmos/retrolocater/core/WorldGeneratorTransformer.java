package com.cosmos.retrolocater.core;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Wraps every mod's WorldGenerator#generate(World, Random, BlockPos) with WorldGenCapture.beginFeature/endFeature,
 * so structures get named after the feature class that built them rather than the IWorldGenerator or event
 * handler that happened to call it. Mixins can't do this: the method is abstract in WorldGenerator and the
 * subclasses aren't known in advance.
 * <p>
 * Vanilla generators are left alone on purpose: their blocks belong to whichever mod code called them.
 */
public class WorldGeneratorTransformer implements IClassTransformer {

    private static final String DESCRIPTOR = "(Lnet/minecraft/world/World;Ljava/util/Random;Lnet/minecraft/util/math/BlockPos;)Z";
    private static final byte[] DESCRIPTOR_BYTES = DESCRIPTOR.getBytes(StandardCharsets.UTF_8);
    private static final String CAPTURE = "com/cosmos/retrolocater/record/WorldGenCapture";
    /**
     * Features some mods build through their own overload, generate(World, Random, BlockPos, ...more), instead of the
     * WorldGenerator method: wrapped too, by class, so a mod's other overloads keep being recorded as before. Ice and
     * Fire: RotN Edition's dragon roosts.
     */
    private static final Set<String> OVERLOAD_FEATURES = new HashSet<>(Arrays.asList(
            "com.github.alexthe666.iceandfire.world.gen.WorldGenFireDragonRoosts",
            "com.github.alexthe666.iceandfire.world.gen.WorldGenIceDragonRoosts",
            "com.github.alexthe666.iceandfire.world.gen.WorldGenLightningDragonRoosts"));
    private static final String OVERLOAD_PREFIX = "(Lnet/minecraft/world/World;Ljava/util/Random;Lnet/minecraft/util/math/BlockPos;";

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass) {
        boolean overloads = OVERLOAD_FEATURES.contains(transformedName);
        if (basicClass == null || isExcluded(transformedName) || !overloads && !contains(basicClass, DESCRIPTOR_BYTES)) {
            return basicClass;
        }
        ClassNode node = new ClassNode();
        new ClassReader(basicClass).accept(node, 0);
        boolean changed = false;
        for (MethodNode method : node.methods) {
            if (isGenerate(method) || overloads && isGenerateOverload(method)) {
                patch(method);
                changed = true;
            }
        }
        if (!changed) {
            return basicClass;
        }
        // Only straight-line code is inserted, existing stack map frames stay valid
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static boolean isExcluded(String className) {
        return className.startsWith("net.minecraft.") || className.startsWith("net.minecraftforge.")
                || className.startsWith("com.cosmos.retrolocater.") || className.startsWith("java")
                || className.startsWith("sun.") || className.startsWith("org.objectweb.") || className.startsWith("org.spongepowered.");
    }

    private static boolean isGenerate(MethodNode method) {
        // SRG name in production (we sort after the deobfuscation transformer), MCP name in the dev environment
        return DESCRIPTOR.equals(method.desc) && ("func_180709_b".equals(method.name) || "generate".equals(method.name))
                && (method.access & (Opcodes.ACC_STATIC | Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) == 0;
    }

    private static boolean isGenerateOverload(MethodNode method) {
        return "generate".equals(method.name) && method.desc.startsWith(OVERLOAD_PREFIX) && method.desc.endsWith(")Z")
                && !DESCRIPTOR.equals(method.desc) && (method.access & (Opcodes.ACC_STATIC | Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) == 0;
    }

    private static void patch(MethodNode method) {
        InsnList begin = new InsnList();
        begin.add(new VarInsnNode(Opcodes.ALOAD, 0));
        begin.add(new VarInsnNode(Opcodes.ALOAD, 1));
        begin.add(new MethodInsnNode(Opcodes.INVOKESTATIC, CAPTURE, "beginFeature", "(Ljava/lang/Object;Lnet/minecraft/world/World;)V", false));
        method.instructions.insert(begin);
        // A throw skips endFeature, the enclosing frame cleans up after it
        for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() == Opcodes.IRETURN) {
                method.instructions.insertBefore(insn, new MethodInsnNode(Opcodes.INVOKESTATIC, CAPTURE, "endFeature", "()V", false));
            }
        }
    }

    private static boolean contains(byte[] haystack, byte[] needle) {
        outer:
        for (int i = 0, last = haystack.length - needle.length; i <= last; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (haystack[i + j] != needle[j]) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }

}
