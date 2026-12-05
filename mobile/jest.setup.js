jest.mock('@react-native-async-storage/async-storage', () =>
  require('@react-native-async-storage/async-storage/jest/async-storage-mock')
);

jest.mock('expo-secure-store', () => ({
  getItemAsync: jest.fn(async () => null),
  setItemAsync: jest.fn(async () => undefined),
  deleteItemAsync: jest.fn(async () => undefined),
}));

jest.mock('expo-file-system', () => {
  class MockFile {
    constructor(...uris) {
      this.uri = uris.map(String).join('/');
    }
    async bytes() {
      return new Uint8Array([0x89, 0x50, 0x4e, 0x47]);
    }
    static downloadFileAsync = jest.fn();
  }
  return {
    File: MockFile,
    Paths: { cache: 'file:///cache' },
  };
});
