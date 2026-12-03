package net.ty.createcraftedbeginning.gas.network.segment;

import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.ty.createcraftedbeginning.api.gas.GasCapabilities;
import net.ty.createcraftedbeginning.api.gas.handler.GasStorageHandler;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment.PressureModel;
import net.ty.createcraftedbeginning.content.airtights.airtighttank.AbstractAirtightTankBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtighttank.AirtightTankBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.boilersteamoutlet.BoilerSteamOutletBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.portablegasinterface.PortableGasInterfaceBlockEntity;
import net.ty.createcraftedbeginning.gas.behaviour.SmartGasTankBehaviour;
import net.ty.createcraftedbeginning.gas.network.GasContactDependencies;
import net.ty.createcraftedbeginning.gas.network.GasNetworkChunks;
import net.ty.createcraftedbeginning.gas.network.segment.ledger.PortReceipts;
import net.ty.createcraftedbeginning.gas.storage.CreativeGasReservoir;
import net.ty.createcraftedbeginning.gas.storage.GasStorageOwner;
import net.ty.createcraftedbeginning.gas.storage.GasStoragePortProvider;
import net.ty.createcraftedbeginning.gas.storage.GasTank;
import net.ty.createcraftedbeginning.gas.storage.NetworkStorageSlots;
import net.ty.createcraftedbeginning.gas.storage.NetworkStorageSlots.Slot;
import net.ty.createcraftedbeginning.gas.storage.SmartGasTank;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class LocalStoragePorts {
    private static final int MAX_COMPARTMENTS = 64;

    private LocalStoragePorts() {
    }

    static @Nullable ResolvedStoragePort findPort(ServerLevel level, BlockPos pos, Direction side) {
        return findPort(level, pos, side, 0);
    }

    static @Nullable ResolvedStoragePort findPort(ServerLevel level, BlockPos pos, Direction side, int slot) {
        if (!GasNetworkChunks.isLoaded(level, pos)) {
            return null;
        }

        BlockEntity contactEntity = level.getBlockEntity(pos);
        if (contactEntity == null || contactEntity.isRemoved()) {
            return null;
        }

        BlockEntity storageOwner = contactEntity instanceof AbstractAirtightTankBlockEntity ? contactEntity : GasStorageOwner.find(contactEntity);
        if (storageOwner == null || storageOwner.isRemoved() || !GasNetworkChunks.isLoaded(level, storageOwner.getBlockPos()) || !(level.getCapability(GasCapabilities.BLOCK, pos, side) instanceof GasStorageHandler handler)) {
            return null;
        }

        int count = handler.getTanks();
        if (slot < 0 || slot >= count) {
            return null;
        }

        if (handler instanceof NetworkStorageSlots slots) {
            Slot member = slots.networkSlot(slot);
            if (member == null) {
                return null;
            }

            BlockEntity owner = member.owner();
            if (owner.isRemoved() || !GasNetworkChunks.isLoaded(level, owner.getBlockPos()) || level.getBlockEntity(owner.getBlockPos()) != owner) {
                return null;
            }

            return new ResolvedStoragePort(contactEntity, owner, member.access(), handler, member.access(), 1, 1, Axis.Y);
        }

        if (contactEntity instanceof PortableGasInterfaceBlockEntity dock) {
            GasPressureCompartment access = dock.getDockedCompartment(slot);
            if (access == null || !(access.getCompartmentIdentity() instanceof GasPressureCompartment inventory) || !(inventory instanceof GasTank || inventory instanceof CreativeGasReservoir)) {
                return null;
            }

            return new ResolvedStoragePort(contactEntity, storageOwner, inventory, handler, access, 1, 1, Axis.Y);
        }

        if (count > MAX_COMPARTMENTS || count != 1 && !(storageOwner instanceof GasStoragePortProvider)) {
            return null;
        }

        if (contactEntity instanceof AbstractAirtightTankBlockEntity part) {
            return findTankPort(level, pos, part, handler, slot);
        }

        if (storageOwner instanceof GasStoragePortProvider provider) {
            if (handler != provider.findGasPortHandler()) {
                return null;
            }

            GasPressureCompartment access = handler.getPressureCompartment(slot);
            if (!(access.getCompartmentIdentity() instanceof SmartGasTank inventory)) {
                return null;
            }

            return new ResolvedStoragePort(contactEntity, storageOwner, inventory, handler, access, 1, 1, Axis.Y);
        }

        GasPressureCompartment inventory;
        if (contactEntity instanceof BoilerSteamOutletBlockEntity && handler instanceof GasPressureCompartment compartment && compartment.getCompartmentIdentity() == compartment) {
            inventory = compartment;
        }
        else {
            SmartGasTankBehaviour storage = BlockEntityBehaviour.get(storageOwner, SmartGasTankBehaviour.TYPE);
            if (storage == null || handler != storage.getCapability()) {
                storage = BlockEntityBehaviour.get(storageOwner, SmartGasTankBehaviour.INPUT);
            }

            if (storage == null || handler != storage.getCapability()) {
                return null;
            }

            inventory = storage.getPrimaryHandler();
        }

        GasPressureCompartment access = handler.getPressureCompartment(slot);
        if (access.getCompartmentIdentity() != inventory.getCompartmentIdentity()) {
            return null;
        }

        return new ResolvedStoragePort(contactEntity, storageOwner, inventory, handler, access, 1, 1, Axis.Y);
    }

    static List<IndexedPort> availablePorts(ServerLevel level, BlockPos pos, Direction side) {
        ResolvedStoragePort first = findPort(level, pos, side);
        int count;
        if (first != null) {
            count = first.handler.getTanks();
        }
        else if (GasNetworkChunks.isLoaded(level, pos) && level.getCapability(GasCapabilities.BLOCK, pos, side) instanceof GasStorageHandler handler && (handler instanceof NetworkStorageSlots || level.getBlockEntity(pos) instanceof PortableGasInterfaceBlockEntity)) {
            count = handler.getTanks();
        }
        else {
            return List.of();
        }

        List<IndexedPort> ports = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            ResolvedStoragePort port = index == 0 ? first : findPort(level, pos, side, index);
            if (port != null) {
                ports.add(new IndexedPort(index, port));
            }
        }

        return ports;
    }

    static void collectDependencies(ServerLevel level, BlockPos contact, Set<BlockPos> watched) {
        if (!GasNetworkChunks.isLoaded(level, contact)) {
            return;
        }

        BlockEntity entity = level.getBlockEntity(contact);
        if (entity instanceof GasContactDependencies dependencies && !entity.isRemoved()) {
            dependencies.collectGasContactDependencies(watched::add);
        }

        if (!(entity instanceof AbstractAirtightTankBlockEntity part)) {
            BlockEntity owner = GasStorageOwner.find(entity);
            if (owner != null && owner != entity) {
                watched.add(owner.getBlockPos());
            }

            return;
        }

        BlockPos origin = part.getController();
        if (!origin.equals(contact)) {
            watched.add(origin);
        }

        if (!GasNetworkChunks.isLoaded(level, origin) || !(level.getBlockEntity(origin) instanceof AbstractAirtightTankBlockEntity controller)) {
            return;
        }

        int span = controller.getWidth() - 1;
        BlockPos end = AirtightTankBlockEntity.offsetInMulti(origin, controller.getMainConnectionAxis(), controller.getHeight() - 1, span, span);
        if (origin.getX() == end.getX() && origin.getZ() == end.getZ()) {
            return;
        }

        visitFootprint(origin, end, pos -> {
            watched.add(pos);
            return true;
        });
    }

    static void recordTransfer(ResolvedStoragePort port, PortReceipts receipts) {
        if (port.contactEntity instanceof PortableGasInterfaceBlockEntity dock) {
            dock.transferCommitted(port.handler, port.inventory.getCompartmentIdentity());
        }

        if (port.inventory.getPressureModel() == PressureModel.FIXED) {
            return;
        }

        receipts.record(port.storageOwner);
    }

    static LocalGasNode bind(LocalGasExchange exchange, ResolvedStoragePort port) {
        GasPressureCompartment binding = port.contactEntity instanceof PortableGasInterfaceBlockEntity ? port.access : port.inventory;
        int maxPorts = 2 * port.width * port.width + 4 * port.width * port.height;
        return exchange.bindPort(binding, port.access, maxPorts);
    }

    private static @Nullable ResolvedStoragePort findTankPort(ServerLevel level, BlockPos pos, AbstractAirtightTankBlockEntity part, GasStorageHandler handler, int slot) {
        if (handler != part.getCapability() || !GasNetworkChunks.isLoaded(level, part.getController())) {
            return null;
        }

        AbstractAirtightTankBlockEntity controller = part.getControllerBE();
        if (controller == null || !controller.isController() || controller.isRemoved()) {
            return null;
        }

        int width = controller.getWidth();
        int height = controller.getHeight();
        BlockPos origin = controller.getBlockPos();
        Axis axis = controller.getMainConnectionAxis();
        BlockPos end = AirtightTankBlockEntity.offsetInMulti(origin, axis, height - 1, width - 1, width - 1);
        if (part.getMainConnectionAxis() != axis || !contains(origin, end, pos) || !footprintLoaded(level, origin, end)) {
            return null;
        }

        GasStorageHandler storage = controller.getTankInventory();
        if (!(storage instanceof GasTank) && !(storage instanceof CreativeGasReservoir)) {
            return null;
        }

        GasPressureCompartment inventory = storage.getPressureCompartment(0);
        GasPressureCompartment access = handler.getPressureCompartment(slot);
        if (access.getCompartmentIdentity() != inventory.getCompartmentIdentity()) {
            return null;
        }

        return new ResolvedStoragePort(part, controller, inventory, handler, access, width, height, axis);
    }

    private static boolean contains(BlockPos origin, BlockPos end, BlockPos part) {
        int x = part.getX();
        int y = part.getY();
        int z = part.getZ();
        return x >= origin.getX() && x <= end.getX() && y >= origin.getY() && y <= end.getY() && z >= origin.getZ() && z <= end.getZ();
    }

    private static boolean footprintLoaded(ServerLevel level, BlockPos origin, BlockPos end) {
        return SectionPos.blockToSectionCoord(origin.getX()) == SectionPos.blockToSectionCoord(end.getX()) && SectionPos.blockToSectionCoord(origin.getZ()) == SectionPos.blockToSectionCoord(end.getZ()) || visitFootprint(origin, end, pos -> GasNetworkChunks.isLoaded(level, pos));
    }

    private static boolean visitFootprint(BlockPos origin, BlockPos end, Predicate<BlockPos> visit) {
        int endX = end.getX();
        int endZ = end.getZ();
        int x = origin.getX();
        while (true) {
            int z = origin.getZ();
            while (true) {
                if (!visit.test(new BlockPos(x, origin.getY(), z))) {
                    return false;
                }

                if (z == endZ) {
                    break;
                }

                z = Math.min(z + SectionPos.SECTION_SIZE, endZ);
            }

            if (x == endX) {
                return true;
            }

            x = Math.min(x + SectionPos.SECTION_SIZE, endX);
        }
    }

    record IndexedPort(int index, ResolvedStoragePort port) {
    }

    record ResolvedStoragePort(BlockEntity contactEntity, BlockEntity storageOwner, GasPressureCompartment inventory, GasStorageHandler handler, GasPressureCompartment access, int width, int height, Axis axis) {
        boolean matchesBinding(@Nullable ResolvedStoragePort current) {
            return current != null && current.contactEntity == contactEntity && current.storageOwner == storageOwner && current.inventory == inventory && current.handler == handler && current.width == width && current.height == height && current.axis == axis;
        }
    }
}
