package com.denfop.blocks.state;

import com.denfop.utils.IUDiagnostics;
import com.google.common.collect.ImmutableMap;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraftforge.common.property.IUnlistedProperty;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;

public class TileEntityBlockStateContainer extends BlockStateContainer {


    private final Material material;

    public TileEntityBlockStateContainer(Block blockIn, Material material, IProperty<?>... properties) {
        super(blockIn, properties);
        this.material = material;
    }

    protected BlockStateContainer.StateImplementation createState(
            Block block,
            @NotNull ImmutableMap<IProperty<?>, Comparable<?>> properties,
            ImmutableMap<IUnlistedProperty<?>, Optional<?>> unlistedProperties
    ) {
        return new PropertiesStateInstance(block, properties);
    }


    public class PropertiesStateInstance extends BlockStateContainer.StateImplementation {

        private final Map<IProperty<?>, Comparable<?>> Properties;
        private HashMap<ImmutableMap<IProperty<?>, Comparable<?>>, IBlockState> mapProperties = new HashMap<>();
        private Map<IUnlistedProperty<?>, Object> extraProperties = new HashMap<>();

        private PropertiesStateInstance(Block block, ImmutableMap<IProperty<?>, Comparable<?>> properties) {
            super(block, properties, null);
            this.Properties = new HashMap<>(PropertiesStateInstance.this.getProperties());
        }

        public PropertiesStateInstance(
                PropertiesStateInstance propertiesStateInstance,
                Map<IUnlistedProperty<?>, Object> properties
        ) {
            super(
                    propertiesStateInstance.getBlock(),
                    propertiesStateInstance.getProperties(),
                    propertiesStateInstance.propertyValueTable
            );
            this.Properties = new HashMap<>(PropertiesStateInstance.this.getProperties());
            this.extraProperties = properties;
        }

        @Override
        public Material getMaterial() {
            return TileEntityBlockStateContainer.this.material;
        }

        public HashMap<ImmutableMap<IProperty<?>, Comparable<?>>, IBlockState> getMapProperties() {
            if (this.mapProperties.isEmpty()) {
                this.mapProperties = new HashMap<>();
                for (final IBlockState rawState : TileEntityBlockStateContainer.this.getValidStates()) {
                    this.mapProperties.put(rawState.getProperties(), rawState);
                }
            }
            return mapProperties;
        }

        public boolean hasValue(IUnlistedProperty<?> property) {
            return this.extraProperties.containsKey(property);
        }

        public <T> T getValue(IUnlistedProperty<T> property) {
            T ret = (T) this.extraProperties.get(property);
            return ret;
        }

        public <T> PropertiesStateInstance withProperties(Object... properties) {
            if (properties.length % 2 != 0) {
                throw new IllegalArgumentException("property pairs expected");
            } else {
                Map<IUnlistedProperty<?>, Object> newExtraProperties = new IdentityHashMap(this.extraProperties);
                final IUnlistedProperty<?> property = (IUnlistedProperty<?>) properties[0];
                newExtraProperties.put(property, properties[1]);
                return TileEntityBlockStateContainer.this.new PropertiesStateInstance(this, newExtraProperties);
            }
        }

        public <T extends Comparable<T>, V extends T> PropertiesStateInstance withProperty(IProperty<T> property, V value) {
            for (T value1 : property.getAllowedValues()) {
                V value2 = (V) value1;
                if (value2.equals(value)) {
                    // States are shared objects: the block's default state is handed to item model lookups and to
                    // other mods, and random states are reused by the container. Mutating this.Properties here
                    // would permanently change every later withProperty() call made on the same state (e.g. an
                    // NBTUtil.readBlockState() round trip rewriting the default state's facing). Build the lookup
                    // key from a copy instead and keep this state immutable, like vanilla IBlockState requires.
                    final Map<IProperty<?>, Comparable<?>> key = new HashMap<>(this.Properties);
                    key.put(property, value);
                    if (this.mapProperties.isEmpty()) {
                        // DIAGNOSTIC: this lazy fill is unsynchronized and the map is shared between every
                        // tile of a block (it lives on the block's default state). Chunk meshing calls this
                        // from several RenderChunk worker threads.
                        this.mapProperties = new HashMap<>();
                        for (final IBlockState rawState : TileEntityBlockStateContainer.this.getValidStates()) {
                            this.mapProperties.put(rawState.getProperties(), rawState);
                        }
                        IUDiagnostics.logOnce("fill:" + this.getBlock().getRegistryName() + ":" + System.identityHashCode(this),
                                "withProperty() lazily filled mapProperties"
                                        + " | block=" + this.getBlock().getRegistryName()
                                        + " | receiver=" + IUDiagnostics.props(this.Properties)
                                        + " | states=" + this.mapProperties.size()
                                        + " | thread=" + IUDiagnostics.thread());
                    }
                    final IBlockState result = this.mapProperties.get(key);
                    if (result == null) {
                        IUDiagnostics.log("withProperty() LOOKUP MISS -> returning null (caller will NPE / fall back to type=invalid)"
                                + " | block=" + this.getBlock().getRegistryName()
                                + " | property=" + property.getName() + "=" + value
                                + " | key=" + IUDiagnostics.props(key)
                                + " | receiver=" + IUDiagnostics.props(this.Properties)
                                + " | states=" + this.mapProperties.size()
                                + " | thread=" + IUDiagnostics.thread());
                    }
                    return (PropertiesStateInstance) result;
                }
            }
            IUDiagnostics.logOnce("notallowed:" + this.getBlock().getRegistryName() + ":" + property.getName() + ":" + value,
                    "withProperty() value not in allowedValues -> returning null"
                            + " | block=" + this.getBlock().getRegistryName()
                            + " | property=" + property.getName() + "=" + value
                            + " | receiver=" + IUDiagnostics.props(this.Properties)
                            + " | thread=" + IUDiagnostics.thread());
            return null;
        }


        public boolean hasExtraProperties() {
            return !this.extraProperties.isEmpty();
        }

    }

}
