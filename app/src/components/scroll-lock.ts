import { createContext } from 'react';

/** 다이얼을 만지는 동안 바깥 화면이 대신 움직이지 않도록 스크롤을 잠근다. */
export const ScrollLock = createContext<(locked: boolean) => void>(() => {});
