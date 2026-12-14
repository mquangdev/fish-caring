import { createAsyncThunk, createSlice } from '@reduxjs/toolkit'
import * as feedbackService from '@/services/feedbackService'
import { loggedOut } from './authSlice'
import { toFailure, type Failure, type RequestStatus } from './failure'

export interface FeedbackState {
  /** Status of the last send. */
  status: RequestStatus
  error: string | null
  fieldErrors: Record<string, string>
}

const initialState: FeedbackState = { status: 'idle', error: null, fieldErrors: {} }

/** Sends one message to the developer. Nothing is kept in the app: there is no list of sent messages. */
export const sendFeedback = createAsyncThunk<void, string, { rejectValue: Failure }>(
  'feedback/send',
  async (message, { rejectWithValue }) => {
    try {
      await feedbackService.sendFeedback(message)
    } catch (error) {
      return rejectWithValue(toFailure(error))
    }
  },
)

const feedbackSlice = createSlice({
  name: 'feedback',
  initialState,
  reducers: {
    clearFeedbackError() {
      return initialState
    },
  },
  extraReducers: (builder) => {
    builder
      .addCase(sendFeedback.pending, (state) => {
        state.status = 'loading'
        state.error = null
        state.fieldErrors = {}
      })
      .addCase(sendFeedback.fulfilled, (state) => {
        state.status = 'succeeded'
      })
      .addCase(sendFeedback.rejected, (state, action) => {
        state.status = 'failed'
        state.error = action.payload?.message ?? null
        state.fieldErrors = action.payload?.fieldErrors ?? {}
      })
      .addCase(loggedOut, () => initialState)
  },
})

export const { clearFeedbackError } = feedbackSlice.actions
export default feedbackSlice.reducer
