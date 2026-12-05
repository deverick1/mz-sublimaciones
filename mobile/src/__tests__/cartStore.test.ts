import { createCartStore, type CartItem } from '@/stores/cartStore';

function makeCartItem(overrides: Partial<CartItem> = {}): CartItem {
  return {
    cartItemId: 'item-1',
    productId: 10,
    nombre: 'Remera Básica Lisa',
    precio: 12000,
    precioMayorista: 9500,
    cantidadMinimaMayorista: 10,
    cantidad: 2,
    tipo: 'FISICO_LISO',
    categoriaComercial: 'TEXTIL',
    tecnica: 'NONE',
    tarifaEstampadoId: null,
    insumoBaseId: 5,
    color: 'Blanco',
    talle: 'M',
    foto: '/storage/public/portadas/remera.jpg',
    personalizable: false,
    sinEstampa: true,
    disponibleBajoProduccion: false,
    notas: '',
    archivos: [],
    ...overrides,
  };
}

describe('CartStore (Fase 2 / Base Fase 4)', () => {
  test('shouldAddItemAndComputeTotalUnits_whenAddingToCart', () => {
    // ARRANGE
    const store = createCartStore();

    // ACT
    store.getState().addItem(makeCartItem({ cartItemId: 'a', cantidad: 2 }));
    store.getState().addItem(makeCartItem({ cartItemId: 'b', productId: 11, cantidad: 3 }));

    // ASSERT
    expect(store.getState().items).toHaveLength(2);
    expect(store.getState().totalUnits()).toBe(5);
  });

  test('shouldUpdateQuantityAndNeverDropBelowOne_whenSteppingItemQuantity', () => {
    // ARRANGE
    const store = createCartStore();
    store.getState().addItem(makeCartItem({ cartItemId: 'a', cantidad: 2 }));

    // ACT
    store.getState().updateQuantity('a', 1);
    const afterPlus = store.getState().items[0].cantidad;
    store.getState().updateQuantity('a', -5);
    const afterMinus = store.getState().items[0].cantidad;

    // ASSERT
    expect(afterPlus).toBe(3);
    expect(afterMinus).toBe(1);
  });

  test('shouldRemoveItemAndClearAllItems_whenRequested', () => {
    // ARRANGE
    const store = createCartStore();
    store.getState().addItem(makeCartItem({ cartItemId: 'a' }));
    store.getState().addItem(makeCartItem({ cartItemId: 'b', productId: 12 }));

    // ACT
    store.getState().removeItem('a');
    const remainingIds = store.getState().items.map((i) => i.cartItemId);
    store.getState().clearCart();

    // ASSERT
    expect(remainingIds).toEqual(['b']);
    expect(store.getState().items).toHaveLength(0);
    expect(store.getState().totalUnits()).toBe(0);
  });
});
